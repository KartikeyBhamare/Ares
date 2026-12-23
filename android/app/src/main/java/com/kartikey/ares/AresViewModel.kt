package com.kartikey.ares

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.kartikey.ares.data.AuthRepository
import com.kartikey.ares.data.DayPlan
import com.kartikey.ares.data.DayStatus
import com.kartikey.ares.data.Exercise
import com.kartikey.ares.data.FirestoreWorkoutStore
import com.kartikey.ares.data.ClaudeHandoff
import com.kartikey.ares.data.LocalWorkoutStore
import com.kartikey.ares.data.SetEntry
import com.kartikey.ares.data.SignInException
import com.kartikey.ares.data.Target
import com.kartikey.ares.data.Week
import com.kartikey.ares.data.WeeklyPlan
import com.kartikey.ares.data.WorkoutLog
import com.kartikey.ares.data.WorkoutStore
import com.kartikey.ares.data.isDone
import com.kartikey.ares.data.previousEntry
import com.kartikey.ares.data.status
import com.kartikey.ares.data.streak
import com.kartikey.ares.data.suggestedEntry
import com.kartikey.ares.data.with
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate

sealed interface AuthState {
    /** Checking whether someone is already signed in. */
    data object Loading : AuthState

    /** This build has no Firebase setup, so workouts are kept on the phone. */
    data object Local : AuthState

    data object SignedOut : AuthState

    data class SignedIn(val uid: String, val name: String?, val email: String?, val photoUrl: String? = null) : AuthState
}

enum class Screen { Workout, Progress, Settings }

/** A countdown on screen. Times are [SystemClock.elapsedRealtime] milliseconds. */
sealed interface ActiveTimer {
    val startedAt: Long
    val endsAt: Long

    /** Rest between sets. */
    data class Rest(override val startedAt: Long, override val endsAt: Long) : ActiveTimer

    /** A timed set in progress; it's logged when the countdown ends. */
    data class Work(
        val date: LocalDate,
        val exercise: String,
        val set: Int,
        override val startedAt: Long,
        override val endsAt: Long,
    ) : ActiveTimer
}

/** The "build my plan with Claude" sheet. */
sealed interface PlanBuilderState {
    val text: String

    /**
     * Writing or pasting the plan; [error] says why the last try failed. [askedClaude]: the text
     * went to the Claude app, so Claude's reply is expected back on the clipboard.
     */
    data class Writing(override val text: String = "", val error: String? = null, val askedClaude: Boolean = false) : PlanBuilderState

    /** Claude's plan, to check before it replaces the current one. */
    data class Review(override val text: String, val plan: WeeklyPlan, val notes: List<String>) : PlanBuilderState
}

/** Shown once the last set of the day is ticked. */
data class Celebration(val title: String, val sets: Int, val streak: Int)

data class UiState(
    val today: LocalDate,
    val selectedDate: LocalDate,
    /** A past day unlocked for filling in forgotten sets. */
    val editingDate: LocalDate? = null,
    val screen: Screen = Screen.Workout,
    val timer: ActiveTimer? = null,
    val celebration: Celebration? = null,
    val signingIn: Boolean = false,
    val signInError: String? = null,
    /** The plan builder sheet; null while it's closed. */
    val planBuilder: PlanBuilderState? = null,
) {
    val weekDates: List<LocalDate> get() = Week.datesOf(selectedDate)

    /** Today can always be logged; a past day only once unlocked; future days never. */
    fun canLog(date: LocalDate): Boolean = date == today || date == editingDate
}

/** Everything the workout and history screens can ask for. Defaults do nothing, for previews and tests. */
interface WorkoutActions {
    fun show(screen: Screen) {}
    fun selectDate(date: LocalDate) {}
    fun changeWeek(delta: Int) {}
    fun goToToday() {}
    fun editDay(date: LocalDate) {}
    fun stopEditing() {}

    /** Tick or untick a set; for a timed set today, start (or finish) its countdown. */
    fun tapSet(date: LocalDate, exercise: Exercise, set: Int) {}
    fun saveSet(date: LocalDate, exercise: Exercise, set: Int, entry: SetEntry) {}
    fun clearSet(date: LocalDate, exercise: Exercise, set: Int) {}

    fun addRestTime() {}
    fun stopTimer() {}
    fun finishWorkEarly() {}
    fun dismissCelebration() {}

    // Building the weekly plan. Changes apply to that weekday every week.

    /** Adds [exercise] to [day]'s plan, or replaces the one at [index]. */
    fun saveExercise(day: DayOfWeek, index: Int?, exercise: Exercise) {}
    fun deleteExercise(day: DayOfWeek, index: Int) {}
    fun renameDay(day: DayOfWeek, title: String) {}

    /** Opens the sheet that builds the whole week from written text. */
    fun openPlanBuilder() {}
}

@OptIn(ExperimentalCoroutinesApi::class)
class AresViewModel(
    app: Application,
    private val clock: Clock,
    private val io: CoroutineDispatcher,
) : AndroidViewModel(app), WorkoutActions {

    constructor(app: Application) : this(app, Clock.systemDefaultZone(), Dispatchers.IO)

    private val firebaseReady = FirebaseApp.getApps(app).isNotEmpty()
    private val auth = if (firebaseReady) AuthRepository(FirebaseAuth.getInstance()) else null
    private val prefs = app.getSharedPreferences("ares", Context.MODE_PRIVATE)
    private val haptics = Haptics(app)
    private val sounds = Sounds(app)

    private val localStore by lazy {
        LocalWorkoutStore(File(app.filesDir, "workouts.json"), viewModelScope, io.limitedParallelism(1))
    }

    private val messageChannel = Channel<String>(Channel.BUFFERED)

    /** One-off notices for a snackbar. */
    val messages: Flow<String> = messageChannel.receiveAsFlow()

    val authState: StateFlow<AuthState> = (
        auth?.user?.map { user ->
            if (user == null) AuthState.SignedOut else AuthState.SignedIn(user.uid, user.displayName, user.email, user.photoUrl?.toString())
        } ?: flowOf(AuthState.Local)
        ).stateIn(viewModelScope, SharingStarted.Eagerly, if (firebaseReady) AuthState.Loading else AuthState.Local)

    private sealed interface StoreKey {
        data object Local : StoreKey
        data class Cloud(val uid: String) : StoreKey
    }

    private class ActiveStore(val key: StoreKey, val store: WorkoutStore)

    private val active: StateFlow<ActiveStore?> = authState
        .map { state ->
            when (state) {
                AuthState.Local -> StoreKey.Local
                is AuthState.SignedIn -> StoreKey.Cloud(state.uid)
                else -> null
            }
        }
        .distinctUntilChanged()
        .map { key ->
            when (key) {
                null -> null
                StoreKey.Local -> ActiveStore(key, localStore)
                is StoreKey.Cloud -> ActiveStore(key, FirestoreWorkoutStore(FirebaseFirestore.getInstance(), key.uid, ::reportSaveError))
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val store: WorkoutStore? get() = active.value?.store

    /** The workouts on screen; null until the first copy has loaded. */
    val log: StateFlow<WorkoutLog?> = active
        .flatMapLatest { a ->
            a?.store?.log?.catch { e ->
                messageChannel.trySend("Couldn't load your workouts: ${e.message}")
                emit(emptyMap())
            } ?: flowOf(emptyMap())
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val currentLog: WorkoutLog get() = log.value.orEmpty()

    /** The person's weekly plan; null until it has loaded. */
    val plan: StateFlow<WeeklyPlan?> = active
        .flatMapLatest { a ->
            a?.store?.plan?.catch { e ->
                messageChannel.trySend("Couldn't load your plan: ${e.message}")
                emit(WeeklyPlan())
            } ?: flowOf(WeeklyPlan())
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val currentPlan: WeeklyPlan get() = plan.value ?: WeeklyPlan()

    /**
     * True once there's something real to show: the sign-in screen, or the plan and workouts.
     * The launch screen stays up until then, so the app never flashes an empty day.
     */
    val ready: StateFlow<Boolean> = combine(authState, plan, log) { auth, plan, log ->
        when (auth) {
            AuthState.Loading -> false
            AuthState.SignedOut -> true
            else -> plan != null && log != null
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _ui = MutableStateFlow(today().let { UiState(today = it, selectedDate = it) })
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var timerJob: Job? = null

    init {
        viewModelScope.launch { active.filterNotNull().collect { onStoreReady(it) } }
    }

    private fun today(): LocalDate = LocalDate.now(clock)

    private fun now(): Long = SystemClock.elapsedRealtime()

    // Navigation

    /** Call when the app comes back to the front, in case the date changed. */
    fun refreshToday() {
        val now = today()
        // On a new day, jump to it, as reopening the old app did.
        _ui.update { if (it.today == now) it else it.copy(today = now, selectedDate = now, editingDate = null, celebration = null) }
    }

    override fun show(screen: Screen) = _ui.update { it.copy(screen = screen) }

    override fun selectDate(date: LocalDate) = _ui.update { it.copy(selectedDate = date) }

    override fun changeWeek(delta: Int) = _ui.update { it.copy(selectedDate = it.selectedDate.plusWeeks(delta.toLong())) }

    override fun goToToday() = _ui.update { it.copy(selectedDate = it.today) }

    override fun editDay(date: LocalDate) = _ui.update { if (date < it.today) it.copy(editingDate = date) else it }

    override fun stopEditing() = _ui.update { it.copy(editingDate = null) }

    // Logging sets

    override fun tapSet(date: LocalDate, exercise: Exercise, set: Int) {
        val state = _ui.value
        if (!state.canLog(date)) return
        val timer = state.timer
        if (timer is ActiveTimer.Work && timer.date == date && timer.exercise == exercise.name && timer.set == set) {
            finishWorkEarly()
            return
        }
        if (currentLog.isDone(date, exercise.name, set)) {
            store?.save(date, exercise.name, set, null)
            haptics.untick()
            return
        }
        if (exercise.isTimed && date == state.today) {
            startWork(date, exercise, set)
            haptics.tick()
            return
        }
        logSet(date, exercise, set, currentLog.suggestedEntry(date, exercise, set))
    }

    override fun saveSet(date: LocalDate, exercise: Exercise, set: Int, entry: SetEntry) {
        if (!_ui.value.canLog(date)) return
        if (currentLog.isDone(date, exercise.name, set)) {
            store?.save(date, exercise.name, set, entry)
            haptics.tick()
        } else {
            cancelWorkFor(date, exercise.name, set)
            logSet(date, exercise, set, entry)
        }
    }

    override fun clearSet(date: LocalDate, exercise: Exercise, set: Int) {
        if (!_ui.value.canLog(date)) return
        cancelWorkFor(date, exercise.name, set)
        store?.save(date, exercise.name, set, null)
        haptics.untick()
    }

    /**
     * Saves a newly completed set. Today, that either finishes the workout (celebration)
     * or starts the rest timer; filling in a past day does neither.
     */
    private fun logSet(date: LocalDate, exercise: Exercise, set: Int, entry: SetEntry, quiet: Boolean = false) {
        val target = store ?: return
        val before = currentLog
        val after = before.with(date, exercise.name, set, entry)
        target.save(date, exercise.name, set, entry)

        val state = _ui.value
        val plan = currentPlan.forDay(date.dayOfWeek)
        val finishedDay = !plan.isRest &&
            before.status(date, plan) != DayStatus.Complete && after.status(date, plan) == DayStatus.Complete
        when {
            date != state.today -> if (!quiet) haptics.tick()
            finishedDay -> {
                setTimer(null)
                haptics.celebrate()
                _ui.update { it.copy(celebration = Celebration(plan.displayTitle, plan.totalSets, after.streak(date))) }
            }
            else -> {
                if (!quiet) haptics.tick()
                startRest()
            }
        }
    }

    override fun dismissCelebration() = _ui.update { it.copy(celebration = null) }

    // The weekly plan

    override fun saveExercise(day: DayOfWeek, index: Int?, exercise: Exercise) {
        val name = exercise.name.trim()
        if (name.isEmpty()) return
        updateDay(day) { plan ->
            val list = plan.exercises.toMutableList()
            if (index != null && index in list.indices) list[index] = exercise.copy(name = name) else list += exercise.copy(name = name)
            plan.copy(exercises = list.distinctBy { it.name })
        }
    }

    override fun deleteExercise(day: DayOfWeek, index: Int) =
        updateDay(day) { plan -> plan.copy(exercises = plan.exercises.filterIndexed { i, _ -> i != index }) }

    override fun renameDay(day: DayOfWeek, title: String) = updateDay(day) { it.copy(title = title.trim()) }

    private fun updateDay(day: DayOfWeek, change: (DayPlan) -> DayPlan) {
        val target = store ?: return
        val plan = currentPlan
        target.savePlan(plan.withDay(day, change(plan.forDay(day))))
    }

    // Timers

    private fun startWork(date: LocalDate, exercise: Exercise, set: Int) {
        val seconds = (exercise.target as? Target.Seconds)?.count ?: return
        val start = now()
        setTimer(ActiveTimer.Work(date, exercise.name, set, start, start + seconds * 1000L))
    }

    private fun startRest() {
        val start = now()
        setTimer(ActiveTimer.Rest(start, start + WeeklyPlan.REST_SECONDS * 1000L))
    }

    private fun setTimer(timer: ActiveTimer?) {
        timerJob?.cancel()
        timerJob = null
        _ui.update { it.copy(timer = timer) }
        if (timer != null) {
            timerJob = viewModelScope.launch {
                delay(timer.endsAt - now())
                onTimerEnd(timer)
            }
        }
    }

    private fun onTimerEnd(timer: ActiveTimer) {
        when (timer) {
            is ActiveTimer.Rest -> {
                haptics.timerDone()
                sounds.timerDone()
                setTimer(null)
            }
            is ActiveTimer.Work -> completeWork(timer, ((timer.endsAt - timer.startedAt) / 1000).toInt(), alert = true)
        }
    }

    override fun addRestTime() {
        val rest = _ui.value.timer as? ActiveTimer.Rest ?: return
        setTimer(rest.copy(endsAt = rest.endsAt + 15_000))
    }

    override fun stopTimer() = setTimer(null)

    /** Logs a timed set now, with the time actually held. */
    override fun finishWorkEarly() {
        val work = _ui.value.timer as? ActiveTimer.Work ?: return
        val held = ((now() - work.startedAt + 500) / 1000).toInt().coerceAtLeast(1)
        completeWork(work, held, alert = false)
    }

    private fun completeWork(work: ActiveTimer.Work, seconds: Int, alert: Boolean) {
        setTimer(null)
        val exercise = currentPlan.forDay(work.date.dayOfWeek).exercises.firstOrNull { it.name == work.exercise } ?: return
        if (alert) {
            haptics.timerDone()
            sounds.timerDone()
        }
        val band = currentLog.previousEntry(work.exercise, work.date, work.set)?.band
        logSet(work.date, exercise, work.set, SetEntry(seconds = seconds, band = band), quiet = alert)
    }

    private fun cancelWorkFor(date: LocalDate, exercise: String, set: Int) {
        val work = _ui.value.timer as? ActiveTimer.Work ?: return
        if (work.date == date && work.exercise == exercise && work.set == set) setTimer(null)
    }

    // Account

    suspend fun signIn(activity: Activity) {
        val repo = auth ?: return
        _ui.update { it.copy(signingIn = true, signInError = null) }
        try {
            repo.signInWithGoogle(activity)
        } catch (e: SignInException) {
            _ui.update { it.copy(signInError = e.message) }
        } finally {
            _ui.update { it.copy(signingIn = false) }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            setTimer(null)
            auth?.signOut(getApplication())
            _ui.update { it.copy(screen = Screen.Workout) }
        }
    }

    // Building the plan from text

    override fun openPlanBuilder() = _ui.update { it.copy(planBuilder = it.planBuilder ?: PlanBuilderState.Writing()) }

    fun updatePlanText(text: String) {
        val builder = _ui.value.planBuilder as? PlanBuilderState.Writing ?: return
        // Claude's reply pasted into the box instead of the week: take it as the plan.
        val draft = ClaudeHandoff.readAnswer(text)
        if (draft != null && !draft.plan.isEmpty) {
            _ui.update { it.copy(planBuilder = PlanBuilderState.Review(builder.text, draft.plan, draft.notes)) }
            return
        }
        _ui.update { it.copy(planBuilder = builder.copy(text = text.take(ClaudeHandoff.MAX_TEXT_LENGTH), error = null)) }
    }

    /** The text went to the Claude app; its reply will come back through [useClaudeReply]. */
    fun askedClaude() = _ui.update { state ->
        val builder = state.planBuilder as? PlanBuilderState.Writing ?: return@update state
        state.copy(planBuilder = builder.copy(askedClaude = true, error = null))
    }

    /** "Ask Claude" with no Claude app on the phone: say so in the sheet. */
    fun claudeMissing() = _ui.update { state ->
        val builder = state.planBuilder as? PlanBuilderState.Writing ?: return@update state
        state.copy(planBuilder = builder.copy(error = "Install the Claude app and sign in to it, then tap Ask Claude again.", askedClaude = false))
    }

    /**
     * Reads Claude's reply from the clipboard. [quiet] is for the automatic check on returning to
     * Ares: anything that isn't a plan is ignored. Returns whether it was a plan.
     */
    fun useClaudeReply(reply: String?, quiet: Boolean = false): Boolean {
        val builder = _ui.value.planBuilder as? PlanBuilderState.Writing ?: return false
        val draft = reply?.let(ClaudeHandoff::readAnswer)
        val next = when {
            draft == null -> if (quiet) return false else builder.copy(error = "That isn't Claude's plan. In Claude, tap Copy under its reply, then try again.")
            draft.plan.isEmpty -> builder.copy(error = draft.notes.firstOrNull() ?: "Claude's reply has no exercises in it.", askedClaude = false)
            else -> PlanBuilderState.Review(builder.text, draft.plan, draft.notes)
        }
        _ui.update { it.copy(planBuilder = next) }
        return next is PlanBuilderState.Review
    }

    /**
     * Claude's reply shared straight to Ares from the Claude app (Share, then Ares): opens the plan
     * builder on it, showing the plan to check, or why it isn't one.
     */
    fun receiveSharedReply(reply: String) {
        val text = _ui.value.planBuilder?.text.orEmpty()
        _ui.update { it.copy(planBuilder = PlanBuilderState.Writing(text)) }
        useClaudeReply(reply)
    }

    /** Back from the review to the text, to change it and try again. */
    fun editPlanText() = _ui.update { state ->
        val builder = state.planBuilder as? PlanBuilderState.Review ?: return@update state
        state.copy(planBuilder = PlanBuilderState.Writing(builder.text))
    }

    /** Replaces the weekly plan with the one under review. Logged workouts aren't touched. */
    fun useBuiltPlan() {
        val builder = _ui.value.planBuilder as? PlanBuilderState.Review ?: return
        val target = store ?: return
        target.savePlan(builder.plan)
        _ui.update { it.copy(planBuilder = null, screen = Screen.Workout, selectedDate = it.today, editingDate = null) }
        messageChannel.trySend("Your new plan is in. Tap the pencils to fine-tune it.")
    }

    fun closePlanBuilder() {
        _ui.update { it.copy(planBuilder = null) }
    }

    // History

    /** Deletes every logged workout, on this phone or in the account. The plan stays. */
    fun deleteHistory() {
        val target = store ?: return
        setTimer(null)
        _ui.update { it.copy(editingDate = null, celebration = null) }
        target.deleteHistory()
        messageChannel.trySend("Workout history deleted.")
    }

    private suspend fun onStoreReady(active: ActiveStore) {
        val key = active.key
        if (key is StoreKey.Cloud) uploadLocalData(active.store, key.uid)
    }

    /** The first time an account is used on this phone, copy what was saved here into it. */
    private suspend fun uploadLocalData(cloud: WorkoutStore, uid: String) {
        val done = prefs.getStringSet(PREF_UPLOADED_TO, emptySet()).orEmpty()
        if (uid in done) return
        val local = localStore.log.first()
        if (local.isNotEmpty()) {
            messageChannel.send("Moved ${cloud.import(local)} sets saved on this phone into your account.")
        }
        val localPlan = localStore.plan.first()
        if (!localPlan.isEmpty && cloud.plan.first().isEmpty) cloud.savePlan(localPlan)
        prefs.edit { putStringSet(PREF_UPLOADED_TO, done + uid) }
    }

    private fun reportSaveError(e: Exception) {
        messageChannel.trySend("Couldn't save to your account: ${e.message}")
    }

    private companion object {
        const val PREF_UPLOADED_TO = "localDataUploadedTo"
    }
}

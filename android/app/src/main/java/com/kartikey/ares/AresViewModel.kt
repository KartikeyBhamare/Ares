package com.kartikey.ares

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.kartikey.ares.data.AuthRepository
import com.kartikey.ares.data.LegacyHistory
import com.kartikey.ares.data.OldAppStorage
import com.kartikey.ares.data.SignInException
import com.kartikey.ares.data.Week
import com.kartikey.ares.data.WorkoutLog
import com.kartikey.ares.data.WorkoutRepository
import com.kartikey.ares.data.isDone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate

sealed interface AuthState {
    /** Checking whether someone is already signed in. */
    data object Loading : AuthState

    /** The app was built without google-services.json. */
    data object NotConfigured : AuthState

    data object SignedOut : AuthState

    data class SignedIn(val uid: String, val name: String?, val email: String?) : AuthState
}

enum class Screen { Workout, History }

data class UiState(
    val today: LocalDate,
    val weekOffset: Int,
    val selectedDay: DayOfWeek,
    val screen: Screen = Screen.Workout,
    val signingIn: Boolean = false,
    val signInError: String? = null,
) {
    val weekDates: List<LocalDate> get() = Week.dates(today, weekOffset)
    val selectedDate: LocalDate get() = Week.dateFor(today, weekOffset, selectedDay)
    /** Only today's sets can be ticked, as in the old app. */
    val selectedIsToday: Boolean get() = selectedDate == today
}

@OptIn(ExperimentalCoroutinesApi::class)
class AresViewModel(app: Application) : AndroidViewModel(app) {

    private val firebaseReady = FirebaseApp.getApps(app).isNotEmpty()
    private val auth = if (firebaseReady) AuthRepository(FirebaseAuth.getInstance()) else null
    private val workouts = if (firebaseReady) WorkoutRepository(FirebaseFirestore.getInstance()) else null
    private val prefs = app.getSharedPreferences("ares", Context.MODE_PRIVATE)

    private val messageChannel = Channel<String>(Channel.BUFFERED)

    /** One-off notices for a snackbar. */
    val messages: Flow<String> = messageChannel.receiveAsFlow()

    val authState: StateFlow<AuthState> = (
        auth?.user?.map { user ->
            if (user == null) AuthState.SignedOut else AuthState.SignedIn(user.uid, user.displayName, user.email)
        } ?: flowOf(AuthState.NotConfigured)
        ).stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        if (firebaseReady) AuthState.Loading else AuthState.NotConfigured,
    )

    private val _ui = LocalDate.now().let { MutableStateFlow(UiState(today = it, weekOffset = 0, selectedDay = it.dayOfWeek)) }
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    /** The signed-in person's workouts; null until the first copy arrives. */
    val log: StateFlow<WorkoutLog?> = authState
        .map { (it as? AuthState.SignedIn)?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid ->
            if (uid == null || workouts == null) {
                flowOf(emptyMap())
            } else {
                workouts.observe(uid).catch { e ->
                    messageChannel.trySend("Couldn't load your workouts: ${e.message}")
                    emit(emptyMap())
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            val user = authState.filterIsInstance<AuthState.SignedIn>().first()
            importFromOldApp(user.uid)
        }
    }

    // Navigation and dates

    /** Call when the app comes back to the front, in case the date changed. */
    fun refreshToday() {
        val now = LocalDate.now()
        // On a new day, jump to it, as reopening the old app did.
        _ui.update { if (it.today == now) it else it.copy(today = now, weekOffset = 0, selectedDay = now.dayOfWeek) }
    }

    fun selectDay(day: DayOfWeek) = _ui.update { it.copy(selectedDay = day) }

    /** Moves to the previous (-1) or next (+1) day within the week shown. */
    fun swipeDay(direction: Int) = _ui.update { state ->
        val next = state.selectedDay.value + direction
        if (next in 1..7) state.copy(selectedDay = DayOfWeek.of(next)) else state
    }

    fun changeWeek(delta: Int) = _ui.update { it.copy(weekOffset = it.weekOffset + delta) }

    fun showHistory() = _ui.update { it.copy(screen = Screen.History) }

    fun showWorkout() = _ui.update { it.copy(screen = Screen.Workout) }

    // Logging

    /** Ticks or unticks one of today's sets. Returns true if something changed. */
    fun toggleSet(exercise: String, set: Int): Boolean {
        val user = authState.value as? AuthState.SignedIn ?: return false
        val repo = workouts ?: return false
        val state = _ui.value
        if (!state.selectedIsToday) return false
        val done = log.value.orEmpty().isDone(state.selectedDate, exercise, set)
        repo.setDone(user.uid, state.selectedDate, exercise, set, !done)
            .addOnFailureListener { messageChannel.trySend("Couldn't save that set: ${it.message}") }
        return true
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
            auth?.signOut(getApplication())
            _ui.update { it.copy(screen = Screen.Workout) }
        }
    }

    // Bringing over history from the old app

    /** Imports a backup file saved from the old web version of Ares. */
    fun importFromFile(uri: Uri) {
        val user = authState.value as? AuthState.SignedIn ?: return
        val repo = workouts ?: return
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            val log = text?.let { runCatching { LegacyHistory.parse(it) }.getOrNull() }
            val message = when {
                log == null -> "That file isn't an Ares backup."
                log.isEmpty() -> "No completed sets in that file."
                else -> {
                    val sets = repo.import(user.uid, log, ::reportImportError)
                    "Imported $sets sets from ${log.size} days."
                }
            }
            messageChannel.send(message)
        }
    }

    /**
     * Once per phone: if this app was installed over the old web-based Ares, copy the
     * history it saved into the signed-in account.
     */
    private suspend fun importFromOldApp(uid: String) {
        val repo = workouts ?: return
        if (prefs.getBoolean(PREF_OLD_APP_CHECKED, false)) return
        val raw = OldAppStorage.read(getApplication())
        val log = raw?.let { runCatching { LegacyHistory.parse(it) }.getOrNull() }
        if (!log.isNullOrEmpty()) {
            val sets = repo.import(uid, log, ::reportImportError)
            messageChannel.send("Moved $sets sets from the old Ares app into your account.")
        }
        prefs.edit { putBoolean(PREF_OLD_APP_CHECKED, true) }
    }

    private fun reportImportError(e: Exception) {
        messageChannel.trySend("Couldn't save imported history: ${e.message}")
    }

    private companion object {
        const val PREF_OLD_APP_CHECKED = "oldAppHistoryChecked"
    }
}

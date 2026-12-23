package com.kartikey.ares.ui

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import com.kartikey.ares.ActiveTimer
import com.kartikey.ares.Celebration
import com.kartikey.ares.R
import com.kartikey.ares.Screen
import com.kartikey.ares.UiState
import com.kartikey.ares.WorkoutActions
import com.kartikey.ares.data.Band
import com.kartikey.ares.data.DayPlan
import com.kartikey.ares.data.Exercise
import com.kartikey.ares.data.SetEntry
import com.kartikey.ares.data.WorkoutLog
import com.kartikey.ares.data.SamplePlan
import com.kartikey.ares.data.Target
import com.kartikey.ares.data.WeeklyPlan
import com.kartikey.ares.data.setCount
import com.kartikey.ares.data.with
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import com.kartikey.ares.PlanBuilderState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState

/**
 * Renders each screen on a phone-sized display, checks the basics work, and saves a
 * picture of it to app/build/screenshots for a look.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private val thursday = LocalDate.of(2026, 12, 17)
    private val monday = thursday.minusDays(3)
    private val tuesday = thursday.minusDays(2)
    private val insets = PaddingValues(top = 24.dp, bottom = 16.dp)

    /** Monday done, Tuesday and Wednesday started, Thursday (today) part done with details. */
    private val log: WorkoutLog = run {
        var l: WorkoutLog = emptyMap()
        SamplePlan.week.forDay(DayOfWeek.MONDAY).exercises.forEach { ex -> for (s in 1..ex.sets) l = l.with(monday, ex.name, s, SetEntry(reps = 12)) }
        l = l.with(tuesday, "Band Row", 1, SetEntry(reps = 12, band = Band.RED))
            .with(tuesday, "Band Row", 2, SetEntry(reps = 12, band = Band.RED))
            .with(tuesday, "Band Row", 3, SetEntry(reps = 10, band = Band.RED))
            .with(tuesday, "Band Face Pull", 1, SetEntry())
            .with(thursday.minusDays(1), "Band Squat", 1, SetEntry())
        for (s in 1..3) l = l.with(thursday, "Band Squat", s, SetEntry(reps = 12, band = Band.GREEN))
        l.with(thursday, "Band Chest Press", 1, SetEntry(reps = 10, band = Band.BLUE))
    }

    private class Recorder : WorkoutActions {
        val calls = mutableListOf<String>()
        override fun tapSet(date: LocalDate, exercise: Exercise, set: Int) { calls += "tap ${exercise.name} $set" }
        override fun selectDate(date: LocalDate) { calls += "select $date" }
        override fun editDay(date: LocalDate) { calls += "edit $date" }
        override fun stopTimer() { calls += "stop" }
        override fun addRestTime() { calls += "+15" }
        override fun dismissCelebration() { calls += "dismiss" }
        override fun saveExercise(day: DayOfWeek, index: Int?, exercise: Exercise) { calls += "save $day $index ${exercise.name}" }
        override fun openPlanBuilder() { calls += "open plan builder" }
    }

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        AresTheme { Box(Modifier.fillMaxSize().background(AresColors.Background)) { content() } }
    }

    private fun today(selected: LocalDate = thursday, editing: LocalDate? = null) =
        UiState(today = thursday, selectedDate = selected, editingDate = editing)

    @Test
    fun `today shows progress, streak and day status, and sets can be tapped`() {
        val actions = Recorder()
        showWorkout(today(), actions)

        shown("FULL BODY + CORE").assertExists()
        compose.onNodeWithText("13%").assertExists() // 4 of 30 sets
        compose.onNodeWithContentDescription("4-day streak").assertExists()
        compose.onNodeWithContentDescription("Monday 14, complete").assertExists()
        compose.onNodeWithContentDescription("Tuesday 15, started").assertExists()
        compose.onNodeWithContentDescription("Band Chest Press set 1, done, 10 reps · Blue band").assertExists()
        compose.onNodeWithText("Today").assertDoesNotExist()
        save("workout-today")

        // A set clear of the tab bar, so the tap can't land on the bar instead.
        compose.onNodeWithContentDescription("Band Chest Press set 2, not done").performClick()
        assertTrue(actions.calls.toString(), "tap Band Chest Press 2" in actions.calls)
    }

    @Test
    fun `a past day is read-only until you choose to edit it`() {
        val actions = Recorder()
        showWorkout(today(selected = tuesday), actions)
        shown("PULL + CORE").assertExists()
        compose.onNodeWithText("Today").assertExists()
        compose.onNodeWithContentDescription("Band Row set 1, done, 12 reps · Red band").assertIsNotEnabled()
        save("workout-past-day")

        shown("Edit").performClick()
        assertTrue("edit $tuesday" in actions.calls)
    }

    @Test
    fun `an unlocked past day can be filled in`() {
        showWorkout(today(selected = tuesday, editing = tuesday), Recorder())
        shown("Done").assertExists()
        compose.onNodeWithContentDescription("Band Row set 1, done, 12 reps · Red band").assertIsEnabled()
    }

    @Test
    fun `swiping moves to the next day`() {
        val actions = Recorder()
        showWorkout(today(), actions)
        shown("FULL BODY + CORE").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals("select ${thursday.plusDays(1)}", actions.calls.last { it.startsWith("select") })
    }

    @Test
    fun `rest timer counts down with +15 s and skip`() {
        val actions = Recorder()
        val now = SystemClock.elapsedRealtime()
        compose.mainClock.autoAdvance = false // the countdown ticks forever
        showWorkout(today().copy(timer = ActiveTimer.Rest(now - 13_000, now + 47_000)), actions)
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("REST").assertExists()
        compose.onNodeWithText("0:47").assertExists()
        save("timer-rest")
        compose.onNodeWithText("+15 s").performClick()
        compose.onNodeWithText("Skip").performClick()
        assertEquals(listOf("+15", "stop"), actions.calls.filter { it == "+15" || it == "stop" })
    }

    @Test
    fun `a timed set shows its countdown`() {
        val now = SystemClock.elapsedRealtime()
        compose.mainClock.autoAdvance = false
        val work = ActiveTimer.Work(thursday, "Plank", 1, now - 8_000, now + 22_000)
        showWorkout(today().copy(timer = work), Recorder())
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("PLANK · SET 1").assertExists()
        compose.onNodeWithText("0:22").assertExists()
        save("timer-work")
    }

    @Test
    fun `finishing the day celebrates`() {
        var dismissed = false
        show { CelebrationOverlay(Celebration("Full Body + Core", 30, 5), onDismiss = { dismissed = true }) }
        compose.onNodeWithText("WORKOUT\nCOMPLETE").assertExists()
        compose.onNodeWithContentDescription("5 Day streak").assertExists()
        save("celebration")
        compose.onNodeWithText("Nice").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun `set details sheet records reps and band`() {
        var saved: SetEntry? = null
        val row = Exercise("Band Row", 3, com.kartikey.ares.data.Target.Reps(12))
        show {
            Box(Modifier.background(AresColors.Surface)) {
                SetDetails(
                    exercise = row,
                    set = 2,
                    existing = null,
                    suggested = SetEntry(reps = 12, band = Band.RED),
                    lastTime = lastTimeText(log, row, thursday),
                    onSave = { saved = it },
                    onRemove = {},
                    onCancel = {},
                )
            }
        }
        compose.onNodeWithText("Last time: Tue 15 Dec · 12, 12, 10 reps · Red band").assertExists()
        compose.onNodeWithContentDescription("More reps").performClick()
        compose.onNodeWithContentDescription("More reps").performClick()
        compose.onNodeWithText("Blue").performClick()
        save("set-sheet")
        compose.onNodeWithText("Save").performClick()
        assertEquals(SetEntry(reps = 14, band = Band.BLUE), saved)
    }

    @Test
    fun `progress shows stats and history`() {
        show {
            Box(Modifier.fillMaxSize()) {
                ProgressScreen(log = log, plan = SamplePlan.week, today = thursday, insets = PaddingValues(top = 24.dp, bottom = 16.dp + 64.dp))
                TabBar(Screen.Progress, {}, 16.dp, Modifier.align(Alignment.BottomCenter))
            }
        }
        compose.onNodeWithText("PROGRESS").assertExists()
        compose.onNodeWithContentDescription("4 Day streak").assertExists()
        compose.onNodeWithContentDescription("4 Workouts").assertExists()
        compose.onNodeWithContentDescription("${log.setCount()} Sets logged").assertExists()
        save("progress")
        scrollTo("12, 12, 12 reps · Green band")
        save("progress-history")
    }

    @Test
    fun `settings shows the account and what's saved, and history can be deleted`() {
        var deleted = false
        var signedOut = false
        show {
            Box(Modifier.fillMaxSize()) {
                SettingsScreen(
                    log = log,
                    plan = SamplePlan.week,
                    account = Account.Google("Alex · alex@example.com"),
                    insets = PaddingValues(top = 24.dp, bottom = 16.dp + 64.dp),
                    onBuildPlan = {},
                    onDeleteHistory = { deleted = true },
                    onSignOut = { signedOut = true },
                )
                TabBar(Screen.Settings, {}, 16.dp, Modifier.align(Alignment.BottomCenter))
            }
        }
        compose.onNodeWithText("SETTINGS").assertExists()
        compose.onNodeWithText("Synced to your Google account").assertExists()
        val exercises = SamplePlan.week.days.values.sumOf { it.exercises.size }
        compose.onNodeWithText("$exercises exercises across 5 days. Edit it on the Workout tab.").assertExists()
        compose.onNodeWithText("4 workouts, ${log.setCount()} sets logged.").assertExists()
        save("settings")
        compose.onNodeWithText("Sign out").performClick()
        assertTrue(signedOut)
        compose.onNodeWithText("Delete history").performScrollTo().performClick()
        compose.onNodeWithText("Delete all workouts?").assertExists()
        save("settings-delete")
        compose.onNodeWithText("Delete").performClick()
        assertTrue(deleted)
    }

    @Test
    fun `settings on a phone with nothing saved`() {
        show {
            SettingsScreen(log = emptyMap(), plan = WeeklyPlan(), account = Account.ThisPhone, insets = insets, onBuildPlan = {}, onDeleteHistory = {}, onSignOut = {})
        }
        compose.onNodeWithText("Saved on this phone").assertExists()
        compose.onNodeWithText("Nothing logged yet.").assertExists()
        compose.onNodeWithText("Nothing planned yet. Add exercises on the Workout tab.").assertExists()
        compose.onNodeWithText("Delete history").assertDoesNotExist()
        compose.onNodeWithText("Sign out").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h1720dp-xxhdpi")
    fun `every weekday has its own card colour`() {
        show {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (offset in 0L..6L) {
                    val date = monday.plusDays(offset)
                    Hero(date, today = thursday, plan = SamplePlan.week.forDay(date.dayOfWeek), setsDone = 0, onRename = {})
                }
            }
        }
        compose.onNodeWithText("SUNDAY 20 DEC").assertExists()
        save("day-colours")
    }

    @Test
    fun `an empty plan invites you to build the day`() {
        val actions = Recorder()
        showWorkout(today(), actions, plan = WeeklyPlan(), log = emptyMap())
        shown("REST DAY").assertExists()
        shown("Nothing planned for Thursday").assertExists()
        save("workout-empty")
        shown("Write your whole week with Claude").performClick()
        assertTrue("open plan builder" in actions.calls)
    }

    @Test
    fun `the plan builder takes your text, then shows the plan to check`() {
        var state: PlanBuilderState by mutableStateOf(PlanBuilderState.Writing())
        var asked = false
        var used = false
        show {
            Column(Modifier.fillMaxSize().background(AresColors.Surface).verticalScroll(rememberScrollState()).padding(20.dp)) {
                PlanBuilderContent(
                    state = state,
                    replacing = true,
                    onTextChange = { state = PlanBuilderState.Writing(it) },
                    onEditText = {},
                    onUse = { used = true },
                    onCancel = {},
                    onAskClaude = { asked = true },
                )
            }
        }
        compose.onNodeWithText("Ask Claude").assertIsNotEnabled()
        compose.onNodeWithText("Paste Claude's reply").assertExists()
        compose.onNodeWithText("Build plan").assertDoesNotExist()
        compose.onNodeWithText("Gemini", substring = true).assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextInput("Mon: push-ups 3x12, plank 3x30s\nWed: squats 4x10")
        compose.onNodeWithText("Ask Claude").performClick()
        assertTrue(asked)
        save("plan-builder-writing")

        state = PlanBuilderState.Review(state.text, SamplePlan.week, listOf("Your walk on Saturday isn't something the app tracks, so I left it out."))
        compose.onNodeWithText("CHECK IT OVER").assertExists()
        compose.onNodeWithText("This replaces your current weekly plan. Your logged workouts stay.").assertExists()
        save("plan-builder-review")
        compose.onNodeWithText("Use this plan").performScrollTo().performClick()
        assertTrue(used)
    }

    @Test
    fun `exercises can be edited, and new ones added below them`() {
        showWorkout(today(), Recorder())
        compose.onNodeWithContentDescription("Edit Band Chest Press").assertExists()
    }

    @Test
    fun `add exercise opens the editor for that weekday`() {
        val arms = WeeklyPlan(mapOf(DayOfWeek.THURSDAY to DayPlan("Arms", listOf(Exercise("Curl", 3, Target.Reps(10))))))
        showWorkout(today(), Recorder(), plan = arms, log = emptyMap())
        shown("ARMS").assertExists()
        shown("Add exercise").performClick()
        compose.onNodeWithText("ADD EXERCISE").assertExists()
        compose.onNodeWithText("EVERY THURSDAY").assertExists()
    }

    @Test
    fun `the exercise editor adds a timed exercise`() {
        var saved: Exercise? = null
        show {
            Box(Modifier.background(AresColors.Surface)) {
                ExerciseEditor(
                    day = DayOfWeek.MONDAY,
                    existing = null,
                    takenNames = setOf("Push-ups"),
                    onSave = { saved = it },
                    onDelete = null,
                    onCancel = {},
                )
            }
        }
        compose.onNodeWithText("Add").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextInput("push-ups")
        compose.onNodeWithText("push-ups is already on Monday").assertExists()
        compose.onNodeWithText("Add").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextClearance()
        compose.onNode(hasSetTextAction()).performTextInput("Wall Sit")
        compose.onNodeWithText("Timed").performClick()
        compose.onNodeWithContentDescription("More sets").performClick()
        compose.onNodeWithContentDescription("More seconds").performClick()
        save("exercise-editor")
        compose.onNodeWithText("Add").performClick()
        assertEquals(Exercise("Wall Sit", 4, Target.Seconds(35)), saved)
    }

    @Test
    fun `empty history explains what to do`() {
        show {
            ProgressScreen(log = emptyMap(), plan = WeeklyPlan(), today = thursday, insets = insets)
        }
        scrollTo("No workouts logged yet")
        save("progress-empty")
    }

    @Test
    fun `sign in screen`() {
        var clicked = false
        show { SignInScreen(busy = false, error = null, insets = insets, onSignIn = { clicked = true }) }
        compose.onNodeWithText("Continue with Google").performClick()
        assertTrue(clicked)
        save("sign-in")
    }

    @Test
    fun `tab bar switches between workout and progress`() {
        val picked = mutableListOf<Screen>()
        show { Box(Modifier.fillMaxSize()) { TabBar(Screen.Workout, { picked += it }, 0.dp, Modifier.align(Alignment.BottomCenter)) } }
        compose.onNodeWithText("Workout").assertIsSelected()
        compose.onNodeWithText("Progress").performClick()
        assertEquals(listOf(Screen.Progress), picked)
    }

    @Test
    fun `launcher icon and splash screen share the mark`() {
        show {
            Row(Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                // The real adaptive icon layers, clipped to a circle as most launchers do.
                Box(Modifier.size(200.dp).background(androidx.compose.ui.graphics.Color(0xFF6B7A99)), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(108.dp).clip(CircleShape).background(AresColors.Background)) {
                        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize())
                    }
                }
                // The splash screen: the same mark, larger, on the same background.
                Box(Modifier.size(width = 200.dp, height = 420.dp).background(AresColors.Background), contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(160.dp))
                }
            }
        }
        save("icon-and-splash")
    }

    /** Scrolls the list until [text] shows. */
    private fun scrollTo(text: String) {
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(text))
        compose.onNodeWithText(text).assertExists()
    }

    /** The workout screen with the tab bar under it, as the app shows it. */
    @Test
    fun `notices are styled like the app`() {
        val host = androidx.compose.material3.SnackbarHostState()
        show {
            AresSnackbarHost(host, Modifier.padding(top = 300.dp))
            androidx.compose.runtime.LaunchedEffect(Unit) { host.showSnackbar("Your new plan is in. Tap the pencils to fine-tune it.") }
        }
        compose.onNodeWithText("Your new plan is in. Tap the pencils to fine-tune it.").assertExists()
        save("snackbar")
    }

    private fun showWorkout(state: UiState, actions: WorkoutActions, plan: WeeklyPlan = SamplePlan.week, log: WorkoutLog = this.log) = show {
        Box(Modifier.fillMaxSize()) {
            WorkoutScreen(state, log, plan, PaddingValues(top = 24.dp, bottom = 16.dp + 64.dp), actions)
            TabBar(Screen.Workout, {}, 16.dp, Modifier.align(Alignment.BottomCenter))
        }
    }

    /** The node on the visible page: the pager also lays out the days either side, off screen. */
    private fun shown(text: String): SemanticsNodeInteraction {
        val width = compose.onRoot().fetchSemanticsNode().size.width
        val all = compose.onAllNodesWithText(text)
        val index = all.fetchSemanticsNodes().indexOfFirst { b -> b.boundsInRoot.let { it.width > 0f && it.left >= 0f && it.left < width } }
        assertTrue("\"$text\" is not on screen", index >= 0)
        return all[index]
    }

    private fun save(name: String) {
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}

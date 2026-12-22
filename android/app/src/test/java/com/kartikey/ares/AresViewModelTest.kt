package com.kartikey.ares

import android.app.Application
import android.os.Looper
import com.kartikey.ares.data.Band
import com.kartikey.ares.data.DayPlan
import com.kartikey.ares.data.Exercise
import com.kartikey.ares.data.PlanBuilder
import com.kartikey.ares.data.PlanBuilderException
import com.kartikey.ares.data.PlanDraft
import com.kartikey.ares.data.PlanJson
import com.kartikey.ares.data.SamplePlan
import com.kartikey.ares.data.SetEntry
import com.kartikey.ares.data.Target
import com.kartikey.ares.data.WeeklyPlan
import com.kartikey.ares.data.entry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Runs the real ViewModel with workouts kept on the phone (no Firebase in tests),
 * a fixed date, and Robolectric's clock for the timers.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AresViewModelTest {

    private val thursday = LocalDate.of(2026, 12, 17)
    private val app: Application = RuntimeEnvironment.getApplication()

    /** The app as reopened on [today]. [plan] is saved first unless null (keeping what's saved). */
    private fun viewModel(today: LocalDate = thursday, plan: WeeklyPlan? = SamplePlan.week, builder: PlanBuilder? = null): AresViewModel {
        if (plan != null) File(app.filesDir, "plan.json").writeText(PlanJson.format(plan))
        val clock = Clock.fixed(today.atTime(10, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
        return AresViewModel(app, clock, Dispatchers.Main, builder).also { idle() }
    }

    /** Stands in for Gemini: answers when the test says so. */
    private class FakeBuilder : PlanBuilder {
        val requests = mutableListOf<String>()
        var answer = CompletableDeferred<PlanDraft>()
        override suspend fun build(text: String): PlanDraft {
            requests += text
            return answer.await()
        }
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun advance(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))

    private fun exercise(date: LocalDate, name: String) = SamplePlan.week.forDay(date.dayOfWeek).exercises.first { it.name == name }

    @Test
    fun `without Firebase the app saves on the phone`() {
        val vm = viewModel()
        assertEquals(AuthState.Local, vm.authState.value)
        assertEquals(emptyMap<String, Any>(), vm.log.value)
    }

    @Test
    fun `tapping a set logs the plan and starts the rest timer`() {
        val vm = viewModel()
        vm.tapSet(thursday, exercise(thursday, "Band Squat"), 1)
        idle()
        assertEquals(SetEntry(reps = 12), vm.log.value!!.entry(thursday, "Band Squat", 1))
        assertTrue(vm.ui.value.timer is ActiveTimer.Rest)

        vm.addRestTime()
        advance(WeeklyPlan.REST_SECONDS.toLong())
        assertTrue("+15 s keeps it running", vm.ui.value.timer is ActiveTimer.Rest)
        advance(16)
        assertNull(vm.ui.value.timer)

        vm.tapSet(thursday, exercise(thursday, "Band Squat"), 1)
        idle()
        assertNull("a second tap unticks", vm.log.value!!.entry(thursday, "Band Squat", 1))
    }

    @Test
    fun `the band used last time carries over`() {
        val vm = viewModel()
        val squat = exercise(thursday, "Band Squat")
        vm.saveSet(thursday, squat, 1, SetEntry(reps = 10, band = Band.GREEN))
        idle()
        vm.tapSet(thursday, squat, 2)
        idle()
        assertEquals(SetEntry(reps = 10, band = Band.GREEN), vm.log.value!!.entry(thursday, "Band Squat", 1))
        assertEquals(SetEntry(reps = 12, band = Band.GREEN), vm.log.value!!.entry(thursday, "Band Squat", 2))
    }

    @Test
    fun `a timed set counts down, logs itself, then rests`() {
        val vm = viewModel()
        vm.tapSet(thursday, exercise(thursday, "Plank"), 1)
        idle()
        val work = vm.ui.value.timer as ActiveTimer.Work
        assertEquals("Plank", work.exercise)
        assertNull(vm.log.value!!.entry(thursday, "Plank", 1))

        advance(30)
        assertEquals(SetEntry(seconds = 30), vm.log.value!!.entry(thursday, "Plank", 1))
        assertTrue(vm.ui.value.timer is ActiveTimer.Rest)
    }

    @Test
    fun `finishing a timed set early records the time held`() {
        val vm = viewModel()
        val plank = exercise(thursday, "Plank")
        vm.tapSet(thursday, plank, 2)
        advance(18)
        vm.tapSet(thursday, plank, 2) // tapping the running set finishes it
        idle()
        assertEquals(SetEntry(seconds = 18), vm.log.value!!.entry(thursday, "Plank", 2))
    }

    @Test
    fun `cancelling a timed set logs nothing`() {
        val vm = viewModel()
        vm.tapSet(thursday, exercise(thursday, "Plank"), 1)
        vm.stopTimer()
        advance(40)
        assertNull(vm.log.value!!.entry(thursday, "Plank", 1))
        assertNull(vm.ui.value.timer)
    }

    @Test
    fun `ticking the last set of the day celebrates instead of resting`() {
        val saturday = LocalDate.of(2026, 12, 19)
        val vm = viewModel(today = saturday)
        val stretch = Exercise("Hip Opener", 1, Target.Reps(10))
        vm.renameDay(DayOfWeek.SATURDAY, "Mobility")
        idle()
        vm.saveExercise(DayOfWeek.SATURDAY, null, stretch)
        idle()
        vm.tapSet(saturday, stretch, 1)
        idle()
        val celebration = vm.ui.value.celebration
        assertNotNull(celebration)
        assertEquals("Mobility", celebration!!.title)
        assertEquals(1, celebration.streak)
        assertNull(vm.ui.value.timer)

        vm.dismissCelebration()
        assertNull(vm.ui.value.celebration)
    }

    @Test
    fun `past days are locked until unlocked, and never start timers`() {
        val vm = viewModel()
        val tuesday = thursday.minusDays(2)
        val row = exercise(tuesday, "Band Row")

        vm.tapSet(tuesday, row, 1)
        idle()
        assertNull(vm.log.value!!.entry(tuesday, "Band Row", 1))

        vm.editDay(tuesday)
        vm.tapSet(tuesday, row, 1)
        idle()
        assertEquals(SetEntry(reps = 12), vm.log.value!!.entry(tuesday, "Band Row", 1))
        assertNull(vm.ui.value.timer)

        vm.editDay(thursday.plusDays(1)) // future days can't be unlocked
        assertFalse(vm.ui.value.canLog(thursday.plusDays(1)))
    }

    @Test
    fun `workouts are still there after reopening the app`() {
        viewModel().apply {
            saveSet(thursday, exercise(thursday, "Band Lat Pulldown"), 1, SetEntry(reps = 11, band = Band.BLUE))
            idle()
        }
        val reopened = viewModel()
        assertEquals(SetEntry(reps = 11, band = Band.BLUE), reopened.log.value!!.entry(thursday, "Band Lat Pulldown", 1))
    }

    @Test
    fun `a new user starts with an empty plan and builds their own`() {
        File(app.filesDir, "plan.json").delete()
        val vm = viewModel(plan = null)
        assertEquals(WeeklyPlan(), vm.plan.value)

        val pushUps = Exercise("Push-ups", 3, Target.Reps(15))
        val plank = Exercise("Plank", 2, Target.Seconds(45))
        vm.saveExercise(DayOfWeek.MONDAY, null, pushUps)
        idle()
        vm.saveExercise(DayOfWeek.MONDAY, null, plank)
        idle()
        vm.saveExercise(DayOfWeek.MONDAY, null, Exercise("  Push-ups ", 1, Target.Reps(1))) // same name: ignored
        idle()
        vm.renameDay(DayOfWeek.MONDAY, " Push ")
        idle()
        assertEquals(DayPlan("Push", listOf(pushUps, plank)), vm.plan.value!!.forDay(DayOfWeek.MONDAY))

        vm.saveExercise(DayOfWeek.MONDAY, 0, pushUps.copy(sets = 4)) // edit in place
        idle()
        vm.deleteExercise(DayOfWeek.MONDAY, 1)
        idle()
        assertEquals(listOf(pushUps.copy(sets = 4)), vm.plan.value!!.forDay(DayOfWeek.MONDAY).exercises)

        val reopened = viewModel(plan = null)
        assertEquals(DayPlan("Push", listOf(pushUps.copy(sets = 4))), reopened.plan.value!!.forDay(DayOfWeek.MONDAY))
        assertTrue(reopened.plan.value!!.forDay(DayOfWeek.TUESDAY).isRest)
    }

    @Test
    fun `a plan built from text replaces the week once you accept it, and the log stays`() {
        val builder = FakeBuilder()
        val vm = viewModel(builder = builder)
        vm.tapSet(thursday, exercise(thursday, "Band Squat"), 1)
        idle()
        vm.show(Screen.Settings)
        vm.openPlanBuilder()
        vm.updatePlanText("  Mon: push-ups 3x15, plank 2x45s  ")
        vm.buildPlan()
        idle()
        assertEquals(PlanBuilderState.Working("Mon: push-ups 3x15, plank 2x45s"), vm.ui.value.planBuilder)
        assertEquals(listOf("Mon: push-ups 3x15, plank 2x45s"), builder.requests)

        val monday = DayPlan("Push", listOf(Exercise("Push-ups", 3, Target.Reps(15)), Exercise("Plank", 2, Target.Seconds(45))))
        val built = WeeklyPlan(mapOf(DayOfWeek.MONDAY to monday))
        builder.answer.complete(PlanDraft(built, listOf("No rest days were mentioned.")))
        idle()
        val review = vm.ui.value.planBuilder as PlanBuilderState.Review
        assertEquals(built, review.plan)
        assertEquals(listOf("No rest days were mentioned."), review.notes)
        assertEquals(SamplePlan.week, vm.plan.value) // nothing changes until it's accepted

        vm.editPlanText()
        assertEquals(PlanBuilderState.Writing("Mon: push-ups 3x15, plank 2x45s"), vm.ui.value.planBuilder)
        builder.answer = CompletableDeferred(PlanDraft(built, emptyList()))
        vm.buildPlan()
        idle()
        vm.useBuiltPlan()
        idle()
        assertNull(vm.ui.value.planBuilder)
        assertEquals(Screen.Workout, vm.ui.value.screen)
        assertEquals(built, vm.plan.value)
        assertEquals(built, viewModel(plan = null).plan.value)
        assertNotNull(vm.log.value!!.entry(thursday, "Band Squat", 1))
    }

    @Test
    fun `when Gemini can't build a plan, the text stays with the reason`() {
        val builder = FakeBuilder()
        val vm = viewModel(builder = builder)
        vm.openPlanBuilder()
        vm.updatePlanText("asdf")
        vm.buildPlan()
        builder.answer.completeExceptionally(PlanBuilderException("Couldn't reach the plan builder."))
        idle()
        assertEquals(PlanBuilderState.Writing("asdf", "Couldn't reach the plan builder."), vm.ui.value.planBuilder)

        builder.answer = CompletableDeferred(PlanDraft(WeeklyPlan(), listOf("That doesn't look like a workout plan.")))
        vm.buildPlan()
        idle()
        assertEquals(PlanBuilderState.Writing("asdf", "That doesn't look like a workout plan."), vm.ui.value.planBuilder)

        // Closing while Gemini works drops the answer when it comes.
        builder.answer = CompletableDeferred()
        vm.buildPlan()
        idle()
        vm.closePlanBuilder()
        builder.answer.complete(PlanDraft(SamplePlan.week, emptyList()))
        idle()
        assertNull(vm.ui.value.planBuilder)
        assertEquals(SamplePlan.week, vm.plan.value)
    }

    @Test
    fun `Claude's reply from the clipboard becomes the plan to check`() {
        val vm = viewModel(builder = FakeBuilder())
        vm.openPlanBuilder()
        vm.updatePlanText("Mon: push-ups 3x12")
        vm.askedClaude()
        assertEquals(PlanBuilderState.Writing("Mon: push-ups 3x12", askedClaude = true), vm.ui.value.planBuilder)

        // Coming back with something else on the clipboard changes nothing.
        assertFalse(vm.useClaudeReply("a link", quiet = true))
        assertEquals(PlanBuilderState.Writing("Mon: push-ups 3x12", askedClaude = true), vm.ui.value.planBuilder)
        // Pasting it on purpose says why it didn't work.
        assertFalse(vm.useClaudeReply("a link"))
        assertNotNull((vm.ui.value.planBuilder as PlanBuilderState.Writing).error)

        val reply = """```json
            {"monday": {"title": "Push", "exercises": [{"name": "Push-ups", "sets": 3, "measure": "reps", "amount": 12}]}, "notes": []}
            ```"""
        assertTrue(vm.useClaudeReply(reply, quiet = true))
        val review = vm.ui.value.planBuilder as PlanBuilderState.Review
        assertEquals("Mon: push-ups 3x12", review.text)
        assertEquals(DayPlan("Push", listOf(Exercise("Push-ups", 3, Target.Reps(12)))), review.plan.forDay(DayOfWeek.MONDAY))
        vm.useBuiltPlan()
        idle()
        assertEquals(review.plan, vm.plan.value)
    }

    @Test
    fun `deleting history keeps the plan`() {
        val vm = viewModel()
        vm.tapSet(thursday, exercise(thursday, "Band Squat"), 1)
        idle()
        assertTrue(vm.log.value!!.isNotEmpty())
        vm.deleteHistory()
        idle()
        assertEquals(emptyMap<String, Any>(), vm.log.value)
        assertNull(vm.ui.value.timer)
        assertEquals(SamplePlan.week, vm.plan.value)
        assertEquals(emptyMap<String, Any>(), viewModel().log.value)
    }

    @Test
    fun `week arrows keep the weekday and Today comes back`() {
        val vm = viewModel()
        vm.changeWeek(-1)
        assertEquals(thursday.minusWeeks(1), vm.ui.value.selectedDate)
        vm.goToToday()
        assertEquals(thursday, vm.ui.value.selectedDate)
    }
}

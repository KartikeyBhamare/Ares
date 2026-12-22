package com.kartikey.ares.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class WorkoutLogTest {

    private val thursday = LocalDate.of(2026, 12, 17)
    private val row = Exercise("Band Row", 3, Target.Reps(12))

    private fun log(vararg days: Pair<String, Map<String, Map<Int, SetEntry>>>): WorkoutLog = mapOf(*days)

    @Test
    fun `week runs Monday to Sunday, across a year end`() {
        assertEquals(LocalDate.of(2026, 12, 14), Week.datesOf(thursday).first())
        assertEquals(LocalDate.of(2026, 12, 20), Week.datesOf(LocalDate.of(2026, 12, 20)).last())
        assertEquals(LocalDate.of(2027, 1, 3), Week.datesOf(LocalDate.of(2026, 12, 29)).last())
    }

    @Test
    fun `with adds and removes sets and drops empty days`() {
        val one = emptyMap<String, DayLog>().with(thursday, "Band Row", 2, SetEntry(reps = 10))
        assertEquals(SetEntry(reps = 10), one.entry(thursday, "Band Row", 2))
        assertTrue(one.isDone(thursday, "Band Row", 2))
        assertFalse(one.isDone(thursday, "Band Row", 1))
        assertTrue(one.with(thursday, "Band Row", 2, null).isEmpty())
    }

    @Test
    fun `merge keeps details the incoming log lacks`() {
        val saved = emptyMap<String, DayLog>().with(thursday, "Band Row", 1, SetEntry(reps = 10, band = Band.RED))
        val incoming = emptyMap<String, DayLog>()
            .with(thursday, "Band Row", 1, SetEntry())
            .with(thursday, "Band Row", 2, SetEntry(reps = 12))
        val merged = saved.merge(incoming)
        assertEquals(SetEntry(reps = 10, band = Band.RED), merged.entry(thursday, "Band Row", 1))
        assertEquals(SetEntry(reps = 12), merged.entry(thursday, "Band Row", 2))
        assertEquals(2, merged.setCount())
    }

    @Test
    fun `progress only counts sets in the plan`() {
        val plan = SamplePlan.week.forDay(DayOfWeek.THURSDAY)
        val l = log(
            thursday.toString() to mapOf(
                "Band Squat" to mapOf(1 to SetEntry(), 2 to SetEntry(), 3 to SetEntry()),
                "Plank" to mapOf(1 to SetEntry(), 4 to SetEntry()), // set 4 isn't in a 3-set plan
                "Not In Plan" to mapOf(1 to SetEntry()),
            ),
        )
        assertEquals(4, l.completedSets(thursday, plan))
        assertEquals(30, plan.totalSets)
        assertEquals(DayStatus.Partial, l.status(thursday, plan))
        assertEquals(DayStatus.None, l.status(thursday.plusDays(1), SamplePlan.week.forDay(DayOfWeek.FRIDAY)))
    }

    @Test
    fun `a day with nothing planned is never complete, but still counts for the streak`() {
        val saturday = LocalDate.of(2026, 12, 19)
        val l = emptyMap<String, DayLog>().with(saturday, "Stretching", 1, SetEntry())
        assertEquals(DayStatus.None, l.status(saturday, DayPlan()))
        assertEquals(1, l.streak(saturday))
    }

    @Test
    fun `streak counts back from today, or yesterday if today is empty`() {
        var l: WorkoutLog = emptyMap()
        for (daysAgo in 1L..3L) l = l.with(thursday.minusDays(daysAgo), "Band Row", 1, SetEntry())
        l = l.with(thursday.minusDays(5), "Band Row", 1, SetEntry())
        assertEquals(3, l.streak(thursday))
        assertEquals(4, l.with(thursday, "Band Row", 1, SetEntry()).streak(thursday))
        assertEquals(0, l.streak(thursday.plusDays(2)))
    }

    @Test
    fun `previous entry looks at earlier sets today, then the last session`() {
        val tuesday = thursday.minusDays(2)
        val l = emptyMap<String, DayLog>()
            .with(tuesday.minusDays(7), "Band Row", 1, SetEntry(reps = 8, band = Band.YELLOW))
            .with(tuesday, "Band Row", 1, SetEntry(reps = 12, band = Band.RED))
            .with(tuesday, "Band Row", 3, SetEntry(reps = 10, band = Band.GREEN))
            .with(thursday, "Band Row", 1, SetEntry(reps = 12, band = Band.BLUE))
        assertEquals(Band.BLUE, l.previousEntry("Band Row", thursday, 2)?.band)
        assertEquals(Band.GREEN, l.previousEntry("Band Row", thursday, 1)?.band)
        assertNull(l.previousEntry("Band Squat", thursday, 1))
        assertEquals(tuesday, l.previousSession("Band Row", thursday)?.first)
        assertEquals(2, l.previousSession("Band Row", thursday)?.second?.size)
    }

    @Test
    fun `a quick tap logs the plan with last time's band`() {
        val l = emptyMap<String, DayLog>().with(thursday.minusDays(2), "Band Row", 3, SetEntry(reps = 9, band = Band.GREEN))
        assertEquals(SetEntry(reps = 12, band = Band.GREEN), l.suggestedEntry(thursday, row, 1))
        val plank = Exercise("Plank", 3, Target.Seconds(30))
        assertEquals(SetEntry(seconds = 30), l.suggestedEntry(thursday, plank, 1))
    }

    @Test
    fun `set details read naturally`() {
        assertEquals(
            "12, 12, 10 reps · Red band",
            describeSets(listOf(SetEntry(12, band = Band.RED), SetEntry(12, band = Band.RED), SetEntry(10, band = Band.RED))),
        )
        assertEquals("30, 25 s · Red, Blue bands", describeSets(listOf(SetEntry(seconds = 30, band = Band.RED), SetEntry(seconds = 25, band = Band.BLUE))))
        assertNull(describeSets(listOf(SetEntry(), SetEntry())))
    }

    @Test
    fun `history is newest first, skips empty days and follows plan order`() {
        val l = log(
            "2026-12-14" to mapOf(
                "Plank" to mapOf(2 to SetEntry(seconds = 30), 1 to SetEntry(seconds = 25)),
                "Push-ups" to mapOf(1 to SetEntry()),
                "Zzz Extra" to mapOf(1 to SetEntry()),
                "Band Fly" to mapOf(1 to SetEntry()),
            ),
            "2026-12-15" to mapOf("Band Row" to emptyMap()),
            "2026-12-16" to mapOf("Band Squat" to mapOf(1 to SetEntry())),
            "not-a-date" to mapOf("Band Squat" to mapOf(1 to SetEntry())),
        )
        val history = l.history(SamplePlan.week)
        assertEquals(listOf(LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 14)), history.map { it.date })
        // Monday's plan has Push-ups before Plank; unplanned exercises go last, alphabetically.
        assertEquals(listOf("Push-ups", "Plank", "Band Fly", "Zzz Extra"), history[1].exercises.map { it.exercise })
        // Sets come back in order.
        assertEquals(listOf(25, 30), history[1].exercises[1].entries.map { it.seconds })
    }

    @Test
    fun `a new plan is empty, and days are named after what's in them`() {
        val plan = WeeklyPlan()
        assertTrue(plan.isEmpty)
        DayOfWeek.entries.forEach { assertTrue(plan.forDay(it).isRest) }
        assertEquals("Rest day", plan.forDay(DayOfWeek.MONDAY).displayTitle)
        val friday = SamplePlan.week.forDay(DayOfWeek.FRIDAY)
        assertEquals("Workout", friday.displayTitle)
        assertEquals("Push day", friday.copy(title = " Push day ").displayTitle)
        val plank = SamplePlan.week.forDay(DayOfWeek.MONDAY).exercises.last()
        assertTrue(plank.isTimed)
        assertEquals("3 × 30 s", plank.prescription)
        assertFalse(SamplePlan.week.isEmpty)
    }

    @Test
    fun `the plan is saved and read back unchanged`() {
        val plan = SamplePlan.week.withDay(DayOfWeek.SUNDAY, DayPlan("Rest", emptyList()))
        assertEquals(plan, PlanJson.parse(PlanJson.format(plan)))
        // Anything unreadable is skipped rather than failing the whole plan.
        val messy = PlanJson.fromMap(
            mapOf(
                "monday" to mapOf("title" to "Push", "exercises" to listOf(mapOf("name" to "Dips", "sets" to 99, "reps" to 8), mapOf("sets" to 3), "junk")),
                "funday" to mapOf("title" to "?"),
            ),
        )
        assertEquals(WeeklyPlan(mapOf(DayOfWeek.MONDAY to DayPlan("Push", listOf(Exercise("Dips", Exercise.MAX_SETS, Target.Reps(8)))))), messy)
        assertEquals(WeeklyPlan(), PlanJson.fromMap(null))
    }

    @Test
    fun `best streak and workout count`() {
        var log: WorkoutLog = emptyMap()
        for (d in listOf(1L, 2L, 3L, 5L, 6L)) log = log.with(thursday.minusDays(d), "Band Row", 1, SetEntry())
        log = log.with(thursday.minusDays(9), "Band Row", 1, SetEntry()).with(thursday.minusDays(9), "Band Row", 1, null)
        assertEquals(5, log.activeDays())
        assertEquals(3, log.bestStreak())
        assertEquals(0, emptyMap<String, DayLog>().bestStreak())
    }

    @Test
    fun `workout length estimate`() {
        // Thursday: 9 exercises of 3 × 12 reps (100 s a set with rest) and a plank (90 s a set).
        assertEquals(50, SamplePlan.week.forDay(DayOfWeek.THURSDAY).estimatedMinutes)
        assertNull(SamplePlan.week.forDay(DayOfWeek.SUNDAY).estimatedMinutes)
        assertTrue(SamplePlan.week.forDay(DayOfWeek.SATURDAY).isRest)
        assertFalse(SamplePlan.week.forDay(DayOfWeek.MONDAY).isRest)
    }
}

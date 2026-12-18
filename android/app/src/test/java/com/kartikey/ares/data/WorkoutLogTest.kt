package com.kartikey.ares.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class WorkoutLogTest {

    private val thursday = LocalDate.of(2026, 12, 17)

    @Test
    fun `week runs Monday to Sunday around the given date`() {
        val dates = Week.dates(thursday, 0)
        assertEquals(LocalDate.of(2026, 12, 14), dates.first())
        assertEquals(LocalDate.of(2026, 12, 20), dates.last())
        assertEquals(7, dates.size)
    }

    @Test
    fun `Sunday belongs to the week that started the Monday before`() {
        val sunday = LocalDate.of(2026, 12, 20)
        assertEquals(LocalDate.of(2026, 12, 14), Week.mondayOf(sunday))
    }

    @Test
    fun `week offset moves whole weeks, across a year end`() {
        assertEquals(LocalDate.of(2026, 12, 21), Week.dates(thursday, 1).first())
        assertEquals(LocalDate.of(2027, 1, 1), Week.dateFor(thursday, 2, DayOfWeek.FRIDAY))
        assertEquals(LocalDate.of(2026, 12, 7), Week.dateFor(thursday, -1, DayOfWeek.MONDAY))
    }

    @Test
    fun `completed sets only count sets in the plan`() {
        val plan = WorkoutPlan.forDay(DayOfWeek.THURSDAY)
        val log: WorkoutLog = mapOf(
            thursday.toString() to mapOf(
                "Band Squat" to setOf(1, 2, 3),
                "Plank" to setOf(1, 4), // set 4 isn't in a 3-set plan
                "Not In Plan" to setOf(1),
            ),
        )
        assertEquals(4, log.completedSets(thursday, plan))
        assertEquals(30, plan.totalSets)
        assertTrue(log.isDone(thursday, "Plank", 1))
        assertFalse(log.isDone(thursday, "Plank", 2))
        assertFalse(log.isDone(thursday.plusDays(1), "Plank", 1))
    }

    @Test
    fun `history is newest first, skips empty days and follows plan order`() {
        val log: WorkoutLog = mapOf(
            "2026-12-14" to mapOf("Plank" to setOf(1, 2), "Push-ups" to setOf(1), "Zzz Extra" to setOf(1), "Band Fly" to setOf(1)),
            "2026-12-15" to mapOf("Band Row" to emptySet()),
            "2026-12-16" to mapOf("Band Squat" to setOf(1, 2, 3)),
            "not-a-date" to mapOf("Band Squat" to setOf(1)),
        )
        val history = log.history()
        assertEquals(listOf(LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 14)), history.map { it.date })
        // Monday's plan has Push-ups before Plank; unplanned exercises go last, alphabetically.
        assertEquals(
            listOf(HistoryItem("Push-ups", 1), HistoryItem("Plank", 2), HistoryItem("Band Fly", 1), HistoryItem("Zzz Extra", 1)),
            history[1].exercises,
        )
    }

    @Test
    fun `every weekday has a plan and rest days are the 10K walk`() {
        DayOfWeek.entries.forEach { assertTrue(WorkoutPlan.forDay(it).exercises.isNotEmpty()) }
        val sunday = WorkoutPlan.forDay(DayOfWeek.SUNDAY)
        assertEquals("Rest Day", sunday.title)
        assertEquals(listOf(Exercise(WorkoutPlan.WALK, 1, "10,000 steps")), sunday.exercises)
        assertEquals("3 × 12", WorkoutPlan.forDay(DayOfWeek.MONDAY).exercises.first().prescription)
    }
}

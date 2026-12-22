package com.kartikey.ares.data

import java.text.NumberFormat
import java.time.DayOfWeek

/** What one set of an exercise asks for. */
sealed interface Target {
    data class Reps(val count: Int) : Target

    /** A timed hold or effort; tapping the set starts a countdown. */
    data class Seconds(val count: Int) : Target

    /** The rest-day walk: a single tick, no details. */
    data class Steps(val count: Int) : Target
}

data class Exercise(val name: String, val sets: Int, val target: Target) {
    /** The line shown under the exercise name, e.g. "3 × 12" or "3 × 30 s". */
    val prescription: String
        get() = when (target) {
            is Target.Reps -> "$sets × ${target.count}"
            is Target.Seconds -> "$sets × ${target.count} s"
            is Target.Steps -> "${NumberFormat.getIntegerInstance().format(target.count)} steps"
        }

    val isTimed: Boolean get() = target is Target.Seconds

    /** Whether sets can record reps or seconds and a band (everything but the walk). */
    val hasDetails: Boolean get() = target !is Target.Steps
}

data class DayPlan(val title: String, val exercises: List<Exercise>) {
    val totalSets: Int get() = exercises.sumOf { it.sets }

    /** A rest day: just the walk. */
    val isRest: Boolean get() = exercises.none { it.hasDetails }

    /**
     * Roughly how long the workout takes: about 40 s per set of reps, the hold time for timed
     * sets, and a rest after each set, rounded to 5 minutes. Null for a rest day.
     */
    val estimatedMinutes: Int?
        get() {
            if (isRest) return null
            val seconds = exercises.sumOf { exercise ->
                val work = when (val target = exercise.target) {
                    is Target.Reps -> 40
                    is Target.Seconds -> target.count
                    is Target.Steps -> 0
                }
                exercise.sets * (work + WorkoutPlan.REST_SECONDS)
            }
            return maxOf(5, Math.round(seconds / 300.0).toInt() * 5)
        }
}

/**
 * The weekly programme. Exercise names are also the keys workouts are saved under,
 * so renaming one starts a fresh history for it.
 */
object WorkoutPlan {
    const val WALK = "Walk 10K Steps"

    /** Rest between sets, in seconds. */
    const val REST_SECONDS = 60

    private fun reps(vararg names: String) = names.map { Exercise(it, 3, Target.Reps(12)) }

    private fun timed(name: String) = Exercise(name, 3, Target.Seconds(30))

    private val restDay = DayPlan("Rest Day", listOf(Exercise(WALK, 1, Target.Steps(10_000))))

    private val days: Map<DayOfWeek, DayPlan> = mapOf(
        DayOfWeek.MONDAY to DayPlan(
            "Push + Core",
            reps(
                "Resistance Band Chest Press",
                "Resistance Band Fly",
                "Push-ups",
                "Band Shoulder Press",
                "Band Lateral Raise",
                "Band Triceps Pushdown",
                "Overhead Band Triceps Extension",
                "Reverse Crunch",
            ) + timed("Plank"),
        ),
        DayOfWeek.TUESDAY to DayPlan(
            "Pull + Core",
            reps(
                "Resistance Band Lat Pulldown",
                "Band Row",
                "Band Straight-Arm Pulldown",
                "Band Face Pull",
                "Band Reverse Fly",
                "Band Biceps Curl",
                "Band Hammer Curl",
                "Dead Bug",
                "Bicycle Crunch",
            ),
        ),
        DayOfWeek.WEDNESDAY to DayPlan(
            "Legs + Core",
            reps(
                "Band Squat",
                "Bulgarian Split Squat",
                "Band Reverse Lunge",
                "Band Romanian Deadlift",
                "Band Glute Bridge",
                "Standing Calf Raise",
                "Leg Raise",
            ) + timed("Plank") + timed("Mountain Climbers"),
        ),
        DayOfWeek.THURSDAY to DayPlan(
            "Full Body + Core",
            reps(
                "Band Squat",
                "Band Chest Press",
                "Band Lat Pulldown",
                "Band Romanian Deadlift",
                "Band Shoulder Press",
                "Band Biceps Curl",
                "Band Triceps Pushdown",
                "Reverse Crunch",
                "Russian Twist",
            ) + timed("Plank"),
        ),
        DayOfWeek.FRIDAY to DayPlan(
            "Full Body + Core",
            reps(
                "Bulgarian Split Squat",
                "Band Chest Press / Push-ups",
                "Band Row",
                "Band RDL",
                "Band Lateral Raise",
                "Band Face Pull",
                "Band Hammer Curl",
                "Overhead Band Triceps Extension",
                "Leg Raise",
                "Dead Bug",
            ),
        ),
        DayOfWeek.SATURDAY to restDay,
        DayOfWeek.SUNDAY to restDay,
    )

    fun forDay(day: DayOfWeek): DayPlan = days.getValue(day)
}

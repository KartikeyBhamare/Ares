package com.kartikey.ares.data

import java.time.DayOfWeek

/** One exercise in a day's plan. [prescription] is the line shown under its name. */
data class Exercise(val name: String, val sets: Int, val prescription: String)

data class DayPlan(val title: String, val exercises: List<Exercise>) {
    val totalSets: Int get() = exercises.sumOf { it.sets }
}

/**
 * The weekly programme. Exercise names are also the keys workouts are saved under,
 * so renaming one starts a fresh history for it.
 */
object WorkoutPlan {
    const val WALK = "Walk 10K Steps"

    private fun threeByTwelve(vararg names: String) = names.map { Exercise(it, 3, "3 × 12") }

    private val restDay = DayPlan("Rest Day", listOf(Exercise(WALK, 1, "10,000 steps")))

    private val days: Map<DayOfWeek, DayPlan> = mapOf(
        DayOfWeek.MONDAY to DayPlan(
            "Push + Core",
            threeByTwelve(
                "Resistance Band Chest Press",
                "Resistance Band Fly",
                "Push-ups",
                "Band Shoulder Press",
                "Band Lateral Raise",
                "Band Triceps Pushdown",
                "Overhead Band Triceps Extension",
                "Reverse Crunch",
                "Plank",
            ),
        ),
        DayOfWeek.TUESDAY to DayPlan(
            "Pull + Core",
            threeByTwelve(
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
            threeByTwelve(
                "Band Squat",
                "Bulgarian Split Squat",
                "Band Reverse Lunge",
                "Band Romanian Deadlift",
                "Band Glute Bridge",
                "Standing Calf Raise",
                "Leg Raise",
                "Plank",
                "Mountain Climbers",
            ),
        ),
        DayOfWeek.THURSDAY to DayPlan(
            "Full Body + Core",
            threeByTwelve(
                "Band Squat",
                "Band Chest Press",
                "Band Lat Pulldown",
                "Band Romanian Deadlift",
                "Band Shoulder Press",
                "Band Biceps Curl",
                "Band Triceps Pushdown",
                "Reverse Crunch",
                "Russian Twist",
                "Plank",
            ),
        ),
        DayOfWeek.FRIDAY to DayPlan(
            "Full Body + Core",
            threeByTwelve(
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

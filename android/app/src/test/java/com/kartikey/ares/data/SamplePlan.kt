package com.kartikey.ares.data

import java.time.DayOfWeek

/**
 * A full weekly plan for tests: band training on weekdays, nothing at the weekend.
 * The app itself starts with an empty plan that each person fills in.
 */
object SamplePlan {
    private fun reps(vararg names: String) = names.map { Exercise(it, 3, Target.Reps(12)) }

    private fun timed(name: String) = Exercise(name, 3, Target.Seconds(30))

    val week = WeeklyPlan(
        mapOf(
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
                reps("Band Squat", "Bulgarian Split Squat", "Band Romanian Deadlift", "Leg Raise") + timed("Plank"),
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
            DayOfWeek.FRIDAY to DayPlan("", reps("Bulgarian Split Squat", "Band Row", "Band Face Pull")),
        ),
    )
}

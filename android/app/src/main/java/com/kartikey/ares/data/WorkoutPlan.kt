package com.kartikey.ares.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek

/** What one set of an exercise asks for. */
sealed interface Target {
    data class Reps(val count: Int) : Target

    /** A timed hold or effort; tapping the set starts a countdown. */
    data class Seconds(val count: Int) : Target
}

/**
 * One exercise in a day's plan. Its [name] is also the key its sets are saved under, so
 * renaming an exercise starts a fresh history for it.
 */
data class Exercise(val name: String, val sets: Int, val target: Target) {
    /** The line shown under the exercise name, e.g. "3 × 12" or "3 × 30 s". */
    val prescription: String
        get() = when (target) {
            is Target.Reps -> "$sets × ${target.count}"
            is Target.Seconds -> "$sets × ${target.count} s"
        }

    val isTimed: Boolean get() = target is Target.Seconds

    companion object {
        const val MAX_SETS = 10
        const val MAX_REPS = 100
        const val MAX_SECONDS = 600
    }
}

/** What to do on one weekday. [title] is the person's own name for it, and may be blank. */
data class DayPlan(val title: String = "", val exercises: List<Exercise> = emptyList()) {
    val totalSets: Int get() = exercises.sumOf { it.sets }

    /** Nothing planned: a rest day. */
    val isRest: Boolean get() = exercises.isEmpty()

    /** The name shown for the day: its title, or "Rest day" / "Workout" when it has none. */
    val displayTitle: String get() = title.trim().ifEmpty { if (isRest) "Rest day" else "Workout" }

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
                }
                exercise.sets * (work + WeeklyPlan.REST_SECONDS)
            }
            return maxOf(5, Math.round(seconds / 300.0).toInt() * 5)
        }
}

/** The person's own weekly programme: one [DayPlan] per weekday, repeated every week. */
data class WeeklyPlan(val days: Map<DayOfWeek, DayPlan> = emptyMap()) {
    fun forDay(day: DayOfWeek): DayPlan = days[day] ?: DayPlan()

    fun withDay(day: DayOfWeek, plan: DayPlan): WeeklyPlan = copy(days = days + (day to plan))

    /** Nothing planned on any day. */
    val isEmpty: Boolean get() = days.values.all { it.isRest && it.title.isBlank() }

    companion object {
        /** Rest between sets, in seconds. */
        const val REST_SECONDS = 60
    }
}

/**
 * The saved form of a [WeeklyPlan], used for the file on the phone and, as plain maps, for
 * Firestore: `{"monday": {"title": "Push", "exercises": [{"name": "Push-ups", "sets": 3,
 * "reps": 12}, {"name": "Plank", "sets": 3, "seconds": 30}]}}`.
 */
object PlanJson {
    fun toMap(plan: WeeklyPlan): Map<String, Any> = plan.days
        .filterValues { !it.isRest || it.title.isNotBlank() }
        .entries.associate { (day, dayPlan) ->
            day.name.lowercase() to mapOf(
                "title" to dayPlan.title,
                "exercises" to dayPlan.exercises.map { exercise ->
                    buildMap {
                        put("name", exercise.name)
                        put("sets", exercise.sets)
                        when (val target = exercise.target) {
                            is Target.Reps -> put("reps", target.count)
                            is Target.Seconds -> put("seconds", target.count)
                        }
                    }
                },
            )
        }

    /** Reads what [toMap] wrote. Anything it can't make sense of is skipped. */
    fun fromMap(map: Map<*, *>?): WeeklyPlan {
        if (map == null) return WeeklyPlan()
        val days = DayOfWeek.entries.mapNotNull { day ->
            val fields = map[day.name.lowercase()] as? Map<*, *> ?: return@mapNotNull null
            val exercises = (fields["exercises"] as? List<*>).orEmpty().mapNotNull { item ->
                val e = item as? Map<*, *> ?: return@mapNotNull null
                val name = (e["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val sets = (e["sets"] as? Number)?.toInt()?.coerceIn(1, Exercise.MAX_SETS) ?: return@mapNotNull null
                val reps = (e["reps"] as? Number)?.toInt()
                val seconds = (e["seconds"] as? Number)?.toInt()
                val target = when {
                    seconds != null -> Target.Seconds(seconds.coerceIn(1, Exercise.MAX_SECONDS))
                    reps != null -> Target.Reps(reps.coerceIn(1, Exercise.MAX_REPS))
                    else -> return@mapNotNull null
                }
                Exercise(name, sets, target)
            }.distinctBy { it.name }
            day to DayPlan((fields["title"] as? String).orEmpty(), exercises)
        }
        return WeeklyPlan(days.toMap())
    }

    fun format(plan: WeeklyPlan): String = JSONObject(toMap(plan)).toString()

    fun parse(json: String): WeeklyPlan = fromMap(JSONObject(json).toPlainMap())

    private fun JSONObject.toPlainMap(): Map<String, Any?> = keys().asSequence().associateWith { plain(opt(it)) }

    private fun plain(value: Any?): Any? = when (value) {
        is JSONObject -> value.toPlainMap()
        is JSONArray -> (0 until value.length()).map { plain(value.opt(it)) }
        JSONObject.NULL -> null
        else -> value
    }
}

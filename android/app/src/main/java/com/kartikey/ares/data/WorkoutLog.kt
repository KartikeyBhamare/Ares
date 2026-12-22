package com.kartikey.ares.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Resistance band colours, lightest to heaviest. [argb] is the swatch colour. */
enum class Band(val id: String, val label: String, val argb: Long) {
    YELLOW("yellow", "Yellow", 0xFFFACC15),
    RED("red", "Red", 0xFFEF4444),
    GREEN("green", "Green", 0xFF22C55E),
    BLUE("blue", "Blue", 0xFF3B82F6),
    BLACK("black", "Black", 0xFF2A2D33),
    ;

    companion object {
        fun fromId(id: String?): Band? = entries.firstOrNull { it.id == id }
    }
}

/**
 * One completed set. Details are optional: history brought over from the old app,
 * and the daily walk, have none.
 */
data class SetEntry(val reps: Int? = null, val seconds: Int? = null, val band: Band? = null)

/** Completed sets for one date: exercise → set number (1-based) → details. */
typealias DayLog = Map<String, Map<Int, SetEntry>>

/** Every logged day, keyed by ISO date ("2026-12-18"). */
typealias WorkoutLog = Map<String, DayLog>

fun WorkoutLog.entry(date: LocalDate, exercise: String, set: Int): SetEntry? =
    this[date.toString()]?.get(exercise)?.get(set)

fun WorkoutLog.isDone(date: LocalDate, exercise: String, set: Int): Boolean = entry(date, exercise, set) != null

/** A copy with one set saved, or removed when [entry] is null. */
fun WorkoutLog.with(date: LocalDate, exercise: String, set: Int, entry: SetEntry?): WorkoutLog {
    val key = date.toString()
    val day = this[key].orEmpty()
    val sets = day[exercise].orEmpty().let { if (entry == null) it - set else it + (set to entry) }
    val newDay = if (sets.isEmpty()) day - exercise else day + (exercise to sets)
    return if (newDay.isEmpty()) this - key else this + (key to newDay)
}

/**
 * A copy with [other] added. Where both have the same set, details from [other] win but
 * details it lacks are kept, so importing detail-less history never wipes reps or bands.
 */
fun WorkoutLog.merge(other: WorkoutLog): WorkoutLog {
    var result = this
    for ((date, day) in other) for ((exercise, sets) in day) for ((set, entry) in sets) {
        val d = runCatching { LocalDate.parse(date) }.getOrNull() ?: continue
        val existing = result.entry(d, exercise, set)
        val merged = if (existing == null) entry else SetEntry(
            reps = entry.reps ?: existing.reps,
            seconds = entry.seconds ?: existing.seconds,
            band = entry.band ?: existing.band,
        )
        result = result.with(d, exercise, set, merged)
    }
    return result
}

fun WorkoutLog.setCount(): Int = values.sumOf { day -> day.values.sumOf { it.size } }

/** How many of the plan's sets are done on [date]. Sets beyond the plan don't count. */
fun WorkoutLog.completedSets(date: LocalDate, plan: DayPlan): Int {
    val day = this[date.toString()] ?: return 0
    return plan.exercises.sumOf { ex -> day[ex.name].orEmpty().keys.count { it in 1..ex.sets } }
}

enum class DayStatus { None, Partial, Complete }

fun WorkoutLog.status(date: LocalDate, plan: DayPlan = WorkoutPlan.forDay(date.dayOfWeek)): DayStatus {
    val done = completedSets(date, plan)
    return when {
        done == 0 -> DayStatus.None
        done >= plan.totalSets -> DayStatus.Complete
        else -> DayStatus.Partial
    }
}

/** Whether anything at all was logged on [date]. */
fun WorkoutLog.isActive(date: LocalDate): Boolean = this[date.toString()]?.values?.any { it.isNotEmpty() } == true

/**
 * Days in a row with something logged, ending today. If today has nothing yet the
 * streak still counts up to yesterday, so it isn't lost before you train.
 */
fun WorkoutLog.streak(today: LocalDate): Int {
    var day = if (isActive(today)) today else today.minusDays(1)
    var count = 0
    while (isActive(day)) {
        count++
        day = day.minusDays(1)
    }
    return count
}

/** How many days have anything logged. */
fun WorkoutLog.activeDays(): Int = keys.count { key -> runCatching { isActive(LocalDate.parse(key)) }.getOrDefault(false) }

/** The longest run of days in a row with something logged. */
fun WorkoutLog.bestStreak(): Int {
    val days = keys.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.filter { isActive(it) }.sorted()
    var best = 0
    var run = 0
    var previous: LocalDate? = null
    for (day in days) {
        run = if (previous != null && previous.plusDays(1) == day) run + 1 else 1
        best = maxOf(best, run)
        previous = day
    }
    return best
}

/**
 * The latest set of [exercise] logged before set [set] on [date]: an earlier set the
 * same day, otherwise the last set of the most recent earlier day.
 */
fun WorkoutLog.previousEntry(exercise: String, date: LocalDate, set: Int): SetEntry? {
    this[date.toString()]?.get(exercise)?.filterKeys { it < set }?.maxByOrNull { it.key }?.let { return it.value }
    return previousSession(exercise, date)?.second?.maxByOrNull { it.key }?.value
}

/**
 * What a quick tap records for a set: the planned reps or time, with the band used
 * for this exercise last time. Also the starting values of the set details sheet.
 */
fun WorkoutLog.suggestedEntry(date: LocalDate, exercise: Exercise, set: Int): SetEntry {
    val band = previousEntry(exercise.name, date, set)?.band
    return when (val target = exercise.target) {
        is Target.Reps -> SetEntry(reps = target.count, band = band)
        is Target.Seconds -> SetEntry(seconds = target.count, band = band)
        is Target.Steps -> SetEntry()
    }
}

/** The most recent day before [date] that [exercise] was logged, with its sets. */
fun WorkoutLog.previousSession(exercise: String, date: LocalDate): Pair<LocalDate, Map<Int, SetEntry>>? {
    val before = date.toString()
    // ISO dates sort the same as text, so the newest earlier day is the largest key.
    return keys.filter { it < before && this[it]?.get(exercise).orEmpty().isNotEmpty() }
        .maxOrNull()
        ?.let { key -> runCatching { LocalDate.parse(key) }.getOrNull()?.let { it to this[key]!![exercise]!! } }
}

/** "12, 12, 10 reps · Red band", or null when the sets have no details. */
fun describeSets(entries: Collection<SetEntry>): String? {
    val reps = entries.mapNotNull { it.reps }
    val seconds = entries.mapNotNull { it.seconds }
    val bands = entries.mapNotNull { it.band }.distinct()
    val parts = buildList {
        if (reps.isNotEmpty()) add(reps.joinToString(", ") + " reps")
        if (seconds.isNotEmpty()) add(seconds.joinToString(", ") + " s")
        if (bands.isNotEmpty()) add(bands.joinToString(", ") { it.label } + if (bands.size == 1) " band" else " bands")
    }
    return parts.joinToString(" · ").ifEmpty { null }
}

object Week {
    fun mondayOf(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** The seven dates, Monday to Sunday, of the week holding [date]. */
    fun datesOf(date: LocalDate): List<LocalDate> {
        val monday = mondayOf(date)
        return (0L..6L).map { monday.plusDays(it) }
    }
}

data class HistoryDay(val date: LocalDate, val exercises: List<HistoryItem>)

/** One exercise on one day; [entries] are its sets in order. */
data class HistoryItem(val exercise: String, val entries: List<SetEntry>) {
    val sets: Int get() = entries.size
}

/**
 * Days with at least one completed set, newest first. Within a day, exercises follow
 * that weekday's plan order; anything not in the plan comes after, alphabetically.
 */
fun WorkoutLog.history(): List<HistoryDay> = mapNotNull { (key, day) ->
    val date = runCatching { LocalDate.parse(key) }.getOrNull() ?: return@mapNotNull null
    val order = WorkoutPlan.forDay(date.dayOfWeek).exercises.map { it.name }
    val items = day
        .filterValues { it.isNotEmpty() }
        .map { (exercise, sets) -> HistoryItem(exercise, sets.toSortedMap().values.toList()) }
        .sortedWith(
            compareBy<HistoryItem> { order.indexOf(it.exercise).let { i -> if (i < 0) Int.MAX_VALUE else i } }
                .thenBy { it.exercise },
        )
    if (items.isEmpty()) null else HistoryDay(date, items)
}.sortedByDescending { it.date }

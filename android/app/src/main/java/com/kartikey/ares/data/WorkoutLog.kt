package com.kartikey.ares.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Completed set numbers (1-based) for each exercise on one date. */
typealias DayLog = Map<String, Set<Int>>

/** Every logged day, keyed by ISO date ("2026-12-18"). */
typealias WorkoutLog = Map<String, DayLog>

fun WorkoutLog.isDone(date: LocalDate, exercise: String, set: Int): Boolean =
    this[date.toString()]?.get(exercise)?.contains(set) == true

/** How many of the plan's sets are done on [date]. Sets beyond the plan don't count. */
fun WorkoutLog.completedSets(date: LocalDate, plan: DayPlan): Int {
    val day = this[date.toString()] ?: return 0
    return plan.exercises.sumOf { ex -> day[ex.name].orEmpty().count { it in 1..ex.sets } }
}

object Week {
    fun mondayOf(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** The seven dates (Monday to Sunday) of the week [weekOffset] weeks from the one holding [today]. */
    fun dates(today: LocalDate, weekOffset: Int): List<LocalDate> {
        val monday = mondayOf(today).plusWeeks(weekOffset.toLong())
        return (0L..6L).map { monday.plusDays(it) }
    }

    fun dateFor(today: LocalDate, weekOffset: Int, day: DayOfWeek): LocalDate =
        mondayOf(today).plusWeeks(weekOffset.toLong()).plusDays(day.value - 1L)
}

data class HistoryDay(val date: LocalDate, val exercises: List<HistoryItem>)

data class HistoryItem(val exercise: String, val sets: Int)

/**
 * Days with at least one completed set, newest first. Within a day, exercises follow
 * that weekday's plan order; anything not in the plan comes after, alphabetically.
 */
fun WorkoutLog.history(): List<HistoryDay> = mapNotNull { (key, day) ->
    val date = runCatching { LocalDate.parse(key) }.getOrNull() ?: return@mapNotNull null
    val order = WorkoutPlan.forDay(date.dayOfWeek).exercises.map { it.name }
    val items = day
        .filterValues { it.isNotEmpty() }
        .map { (exercise, sets) -> HistoryItem(exercise, sets.size) }
        .sortedWith(
            compareBy<HistoryItem> { order.indexOf(it.exercise).let { i -> if (i < 0) Int.MAX_VALUE else i } }
                .thenBy { it.exercise },
        )
    if (items.isEmpty()) null else HistoryDay(date, items)
}.sortedByDescending { it.date }

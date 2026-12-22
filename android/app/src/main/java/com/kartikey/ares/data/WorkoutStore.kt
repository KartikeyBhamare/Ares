package com.kartikey.ares.data

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Where workouts are kept: on this phone, or in the signed-in person's Firebase account. */
interface WorkoutStore {
    /** Every logged day, updated live. */
    val log: Flow<WorkoutLog>

    /** The person's weekly plan, updated live; empty until they build one. */
    val plan: Flow<WeeklyPlan>

    /** Replaces the weekly plan. */
    fun savePlan(plan: WeeklyPlan)

    /** Deletes every logged set. The plan stays. */
    fun deleteHistory()

    /** Saves one set, or removes it when [entry] is null. */
    fun save(date: LocalDate, exercise: String, set: Int, entry: SetEntry?)

    /**
     * Adds [log] to what's saved, as [merge] does: nothing is removed, so importing twice
     * is harmless. Returns the number of sets in [log]. Used to move workouts kept on the
     * phone into an account.
     */
    fun import(log: WorkoutLog): Int
}

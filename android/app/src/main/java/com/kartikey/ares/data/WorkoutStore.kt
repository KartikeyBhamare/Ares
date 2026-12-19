package com.kartikey.ares.data

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Where workouts are kept: on this phone, or in the signed-in person's Firebase account. */
interface WorkoutStore {
    /** Every logged day, updated live. */
    val log: Flow<WorkoutLog>

    /** Saves one set, or removes it when [entry] is null. */
    fun save(date: LocalDate, exercise: String, set: Int, entry: SetEntry?)

    /**
     * Adds [log] to what's saved, as [merge] does: nothing is removed, so importing twice
     * is harmless. Returns the number of sets in [log].
     */
    fun import(log: WorkoutLog): Int
}

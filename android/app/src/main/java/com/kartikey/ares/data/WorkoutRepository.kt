package com.kartikey.ares.data

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.LocalDate

/**
 * Workouts live in Firestore at `users/{uid}/days/{yyyy-MM-dd}`:
 *
 * ```
 * { date: "2026-12-18", sets: { "Band Row": [1, 2, 3], ... }, updatedAt: <server time> }
 * ```
 *
 * Firestore keeps a copy on the phone, so logging works offline and syncs later.
 */
class WorkoutRepository(private val db: FirebaseFirestore) {

    private fun days(uid: String) = db.collection("users").document(uid).collection("days")

    /** Every logged day for [uid], updated live (including this phone's unsynced changes). */
    fun observe(uid: String): Flow<WorkoutLog> = callbackFlow {
        val registration = days(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
            } else if (snapshot != null) {
                trySend(snapshot.documents.associate { it.id to it.toDayLog() })
            }
        }
        awaitClose { registration.remove() }
    }

    /**
     * Marks one set done or not done. The change shows up in [observe] at once; the returned
     * task only finishes once the server has it, so don't wait on it while offline.
     */
    fun setDone(uid: String, date: LocalDate, exercise: String, set: Int, done: Boolean): Task<Void> {
        val change = if (done) FieldValue.arrayUnion(set) else FieldValue.arrayRemove(set)
        return days(uid).document(date.toString()).set(dayUpdate(date.toString(), mapOf(exercise to change)), SetOptions.merge())
    }

    /**
     * Adds [log] to what's already saved. Sets already there stay; nothing is removed, so
     * importing the same history twice is harmless. Returns the number of sets in [log].
     * [onError] is called if the server later rejects the write.
     */
    fun import(uid: String, log: WorkoutLog, onError: (Exception) -> Unit): Int {
        val days = log.filterValues { day -> day.values.any { it.isNotEmpty() } }
        // A Firestore batch holds at most 500 writes.
        days.entries.chunked(400).forEach { chunk ->
            val batch = db.batch()
            for ((date, day) in chunk) {
                val sets = day.filterValues { it.isNotEmpty() }
                    .mapValues { (_, numbers) -> FieldValue.arrayUnion(*numbers.toTypedArray()) }
                batch.set(days(uid).document(date), dayUpdate(date, sets), SetOptions.merge())
            }
            batch.commit().addOnFailureListener(onError)
        }
        return days.values.sumOf { day -> day.values.sumOf { it.size } }
    }

    private fun dayUpdate(date: String, sets: Map<String, Any>) = mapOf(
        "date" to date,
        "sets" to sets,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun DocumentSnapshot.toDayLog(): DayLog {
        val sets = get("sets") as? Map<*, *> ?: return emptyMap()
        return sets.entries.mapNotNull { (name, numbers) ->
            val exercise = name as? String ?: return@mapNotNull null
            exercise to (numbers as? List<*>).orEmpty().mapNotNull { (it as? Number)?.toInt() }.toSet()
        }.toMap()
    }
}

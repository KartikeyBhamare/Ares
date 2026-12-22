package com.kartikey.ares.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.LocalDate

/**
 * The weekly plan in Firestore at `users/{uid}/plan/weekly` (`{ days: <PlanJson map>,
 * updatedAt }`), and workouts at `users/{uid}/days/{yyyy-MM-dd}`:
 *
 * ```
 * { date: "2026-12-18",
 *   sets: { "Band Row": { "1": { done: true, reps: 12, band: "red" }, ... } },
 *   updatedAt: <server time> }
 * ```
 *
 * Firestore keeps a copy on the phone, so logging works offline and syncs later.
 * [onError] hears about writes the server rejects.
 */
class FirestoreWorkoutStore(
    private val db: FirebaseFirestore,
    uid: String,
    private val onError: (Exception) -> Unit,
) : WorkoutStore {

    private val user = db.collection("users").document(uid)
    private val days = user.collection("days")
    private val planDoc = user.collection("plan").document("weekly")

    override val log: Flow<WorkoutLog> = callbackFlow {
        // Includes this phone's unsynced changes, so the screen updates at once.
        val registration = days.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
            } else if (snapshot != null) {
                trySend(snapshot.documents.associate { it.id to it.toDayLog() })
            }
        }
        awaitClose { registration.remove() }
    }

    override val plan: Flow<WeeklyPlan> = callbackFlow {
        val registration = planDoc.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
            } else if (snapshot != null) {
                trySend(PlanJson.fromMap(snapshot.get("days") as? Map<*, *>))
            }
        }
        awaitClose { registration.remove() }
    }

    override fun savePlan(plan: WeeklyPlan) {
        planDoc.set(mapOf("days" to PlanJson.toMap(plan), "updatedAt" to FieldValue.serverTimestamp()))
            .addOnFailureListener(onError)
    }

    override fun deleteHistory() {
        days.get()
            .addOnSuccessListener { snapshot ->
                // A Firestore batch holds at most 500 writes.
                snapshot.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().addOnFailureListener(onError)
                }
            }
            .addOnFailureListener(onError)
    }

    override fun save(date: LocalDate, exercise: String, set: Int, entry: SetEntry?) {
        val value: Any = if (entry == null) FieldValue.delete() else entryFields(entry, replace = true)
        days.document(date.toString())
            .set(dayFields(date.toString(), mapOf(exercise to mapOf(set.toString() to value))), SetOptions.merge())
            .addOnFailureListener(onError)
    }

    override fun import(log: WorkoutLog): Int {
        // A Firestore batch holds at most 500 writes.
        log.entries.chunked(400).forEach { chunk ->
            val batch = db.batch()
            for ((date, day) in chunk) {
                val sets = day.mapValues { (_, entries) ->
                    entries.entries.associate { (set, entry) -> set.toString() to entryFields(entry, replace = false) }
                }
                batch.set(days.document(date), dayFields(date, sets), SetOptions.merge())
            }
            batch.commit().addOnFailureListener(onError)
        }
        return log.setCount()
    }

    private fun dayFields(date: String, sets: Map<String, Any>) = mapOf(
        "date" to date,
        "sets" to sets,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    /**
     * With [replace], missing details are deleted so the saved set matches [entry] exactly;
     * without it they're left alone, which is how imports keep existing details.
     */
    private fun entryFields(entry: SetEntry, replace: Boolean): Map<String, Any> {
        val absent: Any? = if (replace) FieldValue.delete() else null
        return buildMap {
            put("done", true)
            (entry.reps ?: absent)?.let { put("reps", it) }
            (entry.seconds ?: absent)?.let { put("seconds", it) }
            (entry.band?.id ?: absent)?.let { put("band", it) }
        }
    }

    private fun DocumentSnapshot.toDayLog(): DayLog {
        val sets = get("sets") as? Map<*, *> ?: return emptyMap()
        return sets.entries.mapNotNull { (name, value) ->
            val exercise = name as? String ?: return@mapNotNull null
            val entries = (value as? Map<*, *>).orEmpty().entries.mapNotNull { (key, fields) ->
                val set = (key as? String)?.toIntOrNull() ?: return@mapNotNull null
                val map = fields as? Map<*, *>
                set to SetEntry(
                    reps = (map?.get("reps") as? Number)?.toInt(),
                    seconds = (map?.get("seconds") as? Number)?.toInt(),
                    band = Band.fromId(map?.get("band") as? String),
                )
            }.toMap()
            if (entries.isEmpty()) null else exercise to entries
        }.toMap()
    }
}

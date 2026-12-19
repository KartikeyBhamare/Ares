package com.kartikey.ares.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * Keeps workouts in a JSON file on this phone. Used until Firebase is set up; the first
 * sign-in afterwards copies everything here into the account.
 *
 * All reads and writes run one at a time on [io], so it must not run tasks in parallel.
 */
class LocalWorkoutStore(
    private val file: File,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
) : WorkoutStore {

    private val state = MutableStateFlow<WorkoutLog?>(null)

    override val log: Flow<WorkoutLog> = state.filterNotNull()

    init {
        scope.launch(io) { state.value = read() }
    }

    override fun save(date: LocalDate, exercise: String, set: Int, entry: SetEntry?) =
        update { it.with(date, exercise, set, entry) }

    override fun import(log: WorkoutLog): Int {
        update { it.merge(log) }
        return log.setCount()
    }

    private fun update(change: (WorkoutLog) -> WorkoutLog) {
        scope.launch(io) {
            val next = change(state.value ?: read())
            state.value = next
            write(next)
        }
    }

    private fun read(): WorkoutLog =
        runCatching { if (file.exists()) LogJson.parse(file.readText()) else emptyMap() }.getOrElse { emptyMap() }

    private fun write(log: WorkoutLog) {
        // Write to a temporary file first so a crash mid-write can't leave a broken file.
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(LogJson.format(log))
        if (!temp.renameTo(file)) {
            file.writeText(temp.readText())
            temp.delete()
        }
    }
}

/**
 * The file format, which mirrors the Firestore documents:
 * `{"2026-12-18": {"Band Row": {"1": {"reps": 12, "band": "red"}}}}`.
 */
object LogJson {
    fun format(log: WorkoutLog): String {
        val root = JSONObject()
        for ((date, day) in log) {
            val dayJson = JSONObject()
            for ((exercise, sets) in day) {
                val setsJson = JSONObject()
                for ((set, entry) in sets) setsJson.put(set.toString(), entryToJson(entry))
                dayJson.put(exercise, setsJson)
            }
            root.put(date, dayJson)
        }
        return root.toString()
    }

    fun parse(json: String): WorkoutLog {
        val root = JSONObject(json)
        val result = mutableMapOf<String, DayLog>()
        for (date in root.keys()) {
            val dayJson = root.optJSONObject(date) ?: continue
            val day = mutableMapOf<String, Map<Int, SetEntry>>()
            for (exercise in dayJson.keys()) {
                val setsJson = dayJson.optJSONObject(exercise) ?: continue
                val sets = setsJson.keys().asSequence()
                    .mapNotNull { key -> key.toIntOrNull()?.let { it to entryFromJson(setsJson.optJSONObject(key)) } }
                    .toMap()
                if (sets.isNotEmpty()) day[exercise] = sets
            }
            if (day.isNotEmpty()) result[date] = day
        }
        return result
    }

    private fun entryToJson(entry: SetEntry) = JSONObject().apply {
        entry.reps?.let { put("reps", it) }
        entry.seconds?.let { put("seconds", it) }
        entry.band?.let { put("band", it.id) }
    }

    private fun entryFromJson(json: JSONObject?) = SetEntry(
        reps = json?.optInt("reps", -1)?.takeIf { it >= 0 },
        seconds = json?.optInt("seconds", -1)?.takeIf { it >= 0 },
        band = Band.fromId(json?.optString("band", "")),
    )
}

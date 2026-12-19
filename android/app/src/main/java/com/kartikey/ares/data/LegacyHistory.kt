package com.kartikey.ares.data

import org.json.JSONObject
import java.time.LocalDate

/**
 * Reads workout history saved by the old web version of Ares.
 *
 * The old app kept one JSON object in localStorage under [STORAGE_KEY]. Each key is
 * `date|exercise|set` (for example `2026-12-15|Band Row|2`) and each value is `{"done": true}`.
 */
object LegacyHistory {
    const val STORAGE_KEY = "ares-log-v6"

    /**
     * Turns that JSON into a [WorkoutLog]. The old app recorded no reps or bands, so every
     * set comes back as a plain [SetEntry]. Also accepts the object wrapped as
     * `{"ares-log-v6": ...}`, with the inner value as an object or a JSON string.
     *
     * @throws org.json.JSONException if [json] is not a JSON object.
     */
    fun parse(json: String): WorkoutLog {
        val log = unwrap(JSONObject(json.trim()))
        val result = sortedMapOf<String, MutableMap<String, MutableMap<Int, SetEntry>>>()
        for (key in log.keys()) {
            if ((log.opt(key) as? JSONObject)?.optBoolean("done", false) != true) continue
            val parts = key.split("|")
            if (parts.size < 3) continue
            val date = parts.first()
            val set = parts.last().toIntOrNull() ?: continue
            // Exercise names could contain "|", so rejoin everything between date and set.
            val exercise = parts.subList(1, parts.size - 1).joinToString("|")
            if (set < 1 || exercise.isBlank() || runCatching { LocalDate.parse(date) }.isFailure) continue
            result.getOrPut(date) { linkedMapOf() }.getOrPut(exercise) { sortedMapOf() }[set] = SetEntry()
        }
        return result
    }

    private fun unwrap(root: JSONObject): JSONObject {
        val inner: Any? = root.opt(STORAGE_KEY)
        if (inner is JSONObject) return inner
        if (inner is String) return JSONObject(inner)
        return root
    }
}

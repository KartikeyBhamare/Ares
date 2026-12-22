package com.kartikey.ares.data

import org.json.JSONException
import org.json.JSONObject
import java.time.DayOfWeek
import kotlin.math.roundToInt

/** A plan built from the person's text, for them to check before it replaces their own. */
data class PlanDraft(val plan: WeeklyPlan, val notes: List<String>)

/**
 * Builds the plan with the person's own Claude app, on their own Claude plan: Ares hands Claude
 * the text with instructions for a fixed JSON reply, and reads that reply back from the
 * clipboard. Ares never talks to Claude itself.
 */
object ClaudeHandoff {
    /** The Claude Android app. */
    const val CLAUDE_PACKAGE = "com.anthropic.claude"

    /** The longest week description the sheet takes. */
    const val MAX_TEXT_LENGTH = 8000

    private const val MAX_EXERCISES_PER_DAY = 30
    private const val MAX_NAME_LENGTH = 60
    private const val MAX_TITLE_LENGTH = 40
    private const val MAX_NOTES = 3
    private val DAY_KEYS = DayOfWeek.entries.associateWith { it.name.lowercase() }

    /** What Ares sends to Claude: the instructions, then the person's text. */
    private const val PROMPT_START = "I use a workout app called Ares."

    fun prompt(text: String): String = """
        I use a workout app called Ares. Turn my weekly workout routine below into its plan format.

        - If I give a routine, copy it faithfully: the same exercises, order, sets, reps and hold times, on the days I name. Don't add exercises I didn't mention.
        - If I describe goals or limits instead (equipment, days per week, time, level), design a sensible, balanced plan that fits them.
        - title: a short name for the day in 1 to 4 words, like "Push" or "Legs + Core".
        - name: short, in Title Case, like "Band Row", "Push-ups", "Plank". Each name at most once per day.
        - sets: 1 to 10. measure "reps" with amount 1 to 100, or measure "seconds" (holds, planks, timed work) with amount 5 to 600.
        - For a range like "8-12 reps", use the top. Missing sets or reps: 3 sets of 10, or 3 sets of 30 seconds for holds.
        - Write a repeated routine ("same as Monday") out in full on each day. Leave rest days and days I don't mention out.
        - notes: up to 3 short sentences about anything that didn't fit (steps, distances, weights) and how you handled it.

        Reply with only the JSON in one code block, in exactly this shape (lowercase day names, only days with exercises):

        {"monday": {"title": "Push", "exercises": [{"name": "Push-ups", "sets": 3, "measure": "reps", "amount": 12}, {"name": "Plank", "sets": 3, "measure": "seconds", "amount": 30}]}, "notes": []}

        My routine:
        $text
    """.trimIndent()

    /**
     * Reads Claude's reply (copied whole, with or without the code block around it) into a plan.
     * Null when the text isn't a plan, such as anything else on the clipboard.
     */
    fun readAnswer(reply: String): PlanDraft? {
        // The prompt itself (copied when Claude doesn't take shared text) holds an example plan.
        if (PROMPT_START in reply) return null
        val start = reply.indexOf('{')
        val end = reply.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val root = try {
            JSONObject(reply.substring(start, end + 1))
        } catch (e: JSONException) {
            return null
        }
        if (DAY_KEYS.values.none(root::has)) return null
        val days = DAY_KEYS.mapNotNull { (day, key) ->
            val raw = root.optJSONObject(key) ?: return@mapNotNull null
            val items = raw.optJSONArray("exercises") ?: return@mapNotNull null
            val seen = mutableSetOf<String>()
            val exercises = (0 until items.length()).asSequence()
                .mapNotNull { items.optJSONObject(it)?.let(::readExercise) }
                .filter { seen.add(it.name.lowercase()) }
                .take(MAX_EXERCISES_PER_DAY)
                .toList()
            if (exercises.isEmpty()) null else day to DayPlan(raw.optString("title").trim().take(MAX_TITLE_LENGTH), exercises)
        }.toMap()
        val notes = root.optJSONArray("notes")?.let { array ->
            (0 until array.length()).mapNotNull { array.opt(it) as? String }.map(String::trim).filter(String::isNotEmpty)
        }.orEmpty().take(MAX_NOTES)
        return PlanDraft(WeeklyPlan(days), notes)
    }

    private fun readExercise(item: JSONObject): Exercise? {
        val name = (item.opt("name") as? String)?.trim()?.replace(Regex("\\s+"), " ")?.take(MAX_NAME_LENGTH)
        val sets = (item.opt("sets") as? Number)?.toDouble()
        // Also takes the app's own shape, {"reps": 12} or {"seconds": 30}, in case Claude uses it.
        val seconds = (item.opt("seconds") as? Number)?.toDouble()
            ?: (item.opt("amount") as? Number)?.toDouble()?.takeIf { item.opt("measure") == "seconds" }
        val reps = (item.opt("reps") as? Number)?.toDouble() ?: (item.opt("amount") as? Number)?.toDouble()
        if (name.isNullOrEmpty() || sets == null || (seconds == null && reps == null)) return null
        val target = if (seconds != null) {
            Target.Seconds((seconds / 5).roundToInt().coerceIn(1, Exercise.MAX_SECONDS / 5) * 5)
        } else {
            Target.Reps(reps!!.roundToInt().coerceIn(1, Exercise.MAX_REPS))
        }
        return Exercise(name, sets.roundToInt().coerceIn(1, Exercise.MAX_SETS), target)
    }
}

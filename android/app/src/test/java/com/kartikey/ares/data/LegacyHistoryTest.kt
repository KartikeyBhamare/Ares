package com.kartikey.ares.data

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyHistoryTest {

    /** Shaped like what the old web app stored under "ares-log-v6". */
    private val oldAppLog = """
        {
          "2026-12-15|Band Row|1": {"done": true},
          "2026-12-15|Band Row|2": {"done": true},
          "2026-12-15|Band Row|3": {"done": false},
          "2026-12-15|Band Chest Press / Push-ups|1": {"done": true},
          "2026-12-14|Walk 10K Steps|1": {"done": true},
          "2026-12-14|Odd|Name|2": {"done": true},
          "garbage": {"done": true},
          "2026-13-40|Band Row|1": {"done": true},
          "2026-12-15|Band Row|0": {"done": true},
          "2026-12-15|Band Row|x": {"done": true},
          "2026-12-15||1": {"done": true},
          "2026-12-15|Plank|1": true
        }
    """.trimIndent()

    @Test
    fun `reads completed sets and skips undone or malformed entries`() {
        val log = LegacyHistory.parse(oldAppLog)
        assertEquals(setOf("2026-12-14", "2026-12-15"), log.keys)
        assertEquals(setOf(1, 2), log["2026-12-15"]!!["Band Row"]!!.keys)
        assertEquals(setOf(1), log["2026-12-15"]!!["Band Chest Press / Push-ups"]!!.keys)
        assertEquals(setOf(1), log["2026-12-14"]!![WorkoutPlan.WALK]!!.keys)
        assertEquals(setOf(2), log["2026-12-14"]!!["Odd|Name"]!!.keys)
        assertNull(log["2026-12-15"]!!["Plank"])
        // The old app recorded no details.
        assertEquals(SetEntry(), log["2026-12-15"]!!["Band Row"]!![1])
    }

    @Test
    fun `accepts the log wrapped under its storage key, as an object or a string`() {
        val asObject = LegacyHistory.parse("""{"ares-log-v6": $oldAppLog}""")
        val asString = LegacyHistory.parse(org.json.JSONObject().put("ares-log-v6", oldAppLog).toString())
        val plain = LegacyHistory.parse(oldAppLog)
        assertEquals(plain, asObject)
        assertEquals(plain, asString)
    }

    @Test
    fun `an empty log gives no days`() {
        assertTrue(LegacyHistory.parse("{}").isEmpty())
    }

    @Test(expected = JSONException::class)
    fun `text that isn't a JSON object is rejected`() {
        LegacyHistory.parse("not json")
    }

    @Test
    fun `decodes what evaluateJavascript hands back`() {
        assertNull(OldAppStorage.decodeJsResult(null))
        assertNull(OldAppStorage.decodeJsResult("null"))
        assertNull(OldAppStorage.decodeJsResult("\"\""))
        assertEquals("""{"a|b|1":{"done":true}}""", OldAppStorage.decodeJsResult(""""{\"a|b|1\":{\"done\":true}}""""))
    }
}

package com.kartikey.ares.data

import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceDisabledException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.DayOfWeek

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlanBuilderTest {

    private fun day(title: String, vararg exercises: String) =
        """{"title": "$title", "exercises": [${exercises.joinToString()}]}"""

    private fun ex(name: String, sets: Int, measure: String, amount: Int) =
        """{"name": "$name", "sets": $sets, "measure": "$measure", "amount": $amount}"""

    @Test
    fun `Gemini's answer becomes a plan inside the app's limits`() {
        val answer = """
            {
              "monday": ${day("  Push  ", ex(" Push-ups ", 3, "reps", 12), ex("Plank", 14, "seconds", 47), ex("push-ups", 2, "reps", 5), ex("   ", 3, "reps", 10))},
              "tuesday": ${day("Rest")},
              "wednesday": ${day("Legs", ex("Burpees", 3, "reps", 500), ex("Wall  Sit", 0, "seconds", 2))},
              "thursday": ${day("", ex("Squats", 3, "reps", 10))},
              "friday": ${day("")}, "saturday": ${day("")}, "sunday": ${day("")},
              "notes": ["Steps aren't tracked.", "  ", "Two.", "Three.", "Four."]
            }
        """.trimIndent()
        val draft = GeminiPlanBuilder.readAnswer(answer)
        assertEquals(
            DayPlan("Push", listOf(Exercise("Push-ups", 3, Target.Reps(12)), Exercise("Plank", 10, Target.Seconds(45)))),
            draft.plan.forDay(DayOfWeek.MONDAY),
        )
        assertEquals(
            DayPlan("Legs", listOf(Exercise("Burpees", 3, Target.Reps(100)), Exercise("Wall Sit", 1, Target.Seconds(5)))),
            draft.plan.forDay(DayOfWeek.WEDNESDAY),
        )
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY), draft.plan.days.keys)
        assertEquals(listOf("Steps aren't tracked.", "Two.", "Three."), draft.notes)

        assertEquals(PlanDraft(WeeklyPlan(), emptyList()), GeminiPlanBuilder.readAnswer("""{"notes": []}"""))
        assertThrows(PlanBuilderException::class.java) { GeminiPlanBuilder.readAnswer("Sorry, I can't") }
    }

    /** The SDK's exceptions can only be made inside the SDK, so these come through reflection. */
    private inline fun <reified T : Throwable> sdkError(message: String): T =
        T::class.java.getConstructor(String::class.java, Throwable::class.java).newInstance(message, null)

    @Test
    fun `failures become messages for the person`() {
        fun message(e: Throwable) = GeminiPlanBuilder.messageFor(e)
        assertTrue(message(sdkError<ServiceDisabledException>("API has not been used in project")).startsWith("Gemini isn't turned on for Ares yet."))
        assertTrue(message(sdkError<QuotaExceededException>("Quota exceeded")).startsWith("Gemini's free limit is used up"))
        assertTrue(message(sdkError<ServerException>("Firebase App Check token is invalid.")).startsWith("Firebase App Check is blocking Gemini."))
        assertEquals("Couldn't reach Gemini. Check your connection and try again.", message(RuntimeException("x", IOException("offline"))))
        assertEquals("Gemini couldn't build the plan. Try again. (Internal error)", message(sdkError<ServerException>("Internal error")))
    }

    @Test
    fun `the schema asks for every weekday and notes`() {
        val schema = GeminiPlanBuilder.SCHEMA
        assertEquals(DayOfWeek.entries.map { it.name.lowercase() } + "notes", schema.properties!!.keys.toList())
        assertEquals(schema.properties!!.keys.toList(), schema.required)
    }
}

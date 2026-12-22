package com.kartikey.ares.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlanBuilderTest {

    @Test
    fun `the server's plan is read with the app's own limits`() {
        val body = """
            {"plan": {"monday": {"title": "Push", "exercises": [
                {"name": "Push-ups", "sets": 3, "reps": 12},
                {"name": "Plank", "sets": 3, "seconds": 30},
                {"name": "Too Many", "sets": 40, "reps": 12}
            ]}}, "notes": ["Steps aren't tracked.", " "]}
        """.trimIndent()
        val draft = ServerPlanBuilder.readResponse(200, body)
        assertEquals(
            DayPlan("Push", listOf(Exercise("Push-ups", 3, Target.Reps(12)), Exercise("Plank", 3, Target.Seconds(30)), Exercise("Too Many", Exercise.MAX_SETS, Target.Reps(12)))),
            draft.plan.forDay(DayOfWeek.MONDAY),
        )
        assertEquals(listOf("Steps aren't tracked."), draft.notes)
        assertEquals(PlanDraft(WeeklyPlan(), emptyList()), ServerPlanBuilder.readResponse(200, """{"plan": {}, "notes": []}"""))
    }

    @Test
    fun `server errors become messages for the person`() {
        fun message(status: Int, body: String) = assertThrows(PlanBuilderException::class.java) { ServerPlanBuilder.readResponse(status, body) }.message
        assertEquals("Sign in to use the plan builder.", message(401, """{"error": "Sign in to use the plan builder."}"""))
        assertEquals("The plan builder isn't on the server yet.", message(404, "<html>Not found</html>"))
        assertEquals("The plan builder didn't answer properly (error 500). Try again.", message(500, ""))
        assertEquals("The plan builder didn't answer properly (error 200). Try again.", message(200, "not json"))
    }
}

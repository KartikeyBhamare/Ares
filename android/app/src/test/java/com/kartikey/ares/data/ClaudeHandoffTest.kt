package com.kartikey.ares.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ClaudeHandoffTest {

    @Test
    fun `the prompt carries the instructions and the person's week`() {
        val prompt = ClaudeHandoff.prompt("Mon: push-ups 3x12")
        assertTrue(prompt.startsWith("I use a workout app called Ares."))
        assertTrue(prompt.endsWith("My routine:\nMon: push-ups 3x12"))
        assertNull("the prompt's example isn't taken for a plan", ClaudeHandoff.readAnswer(prompt))
    }

    @Test
    fun `Claude's reply is read with or without the code block, inside the app's limits`() {
        val reply = """
            Here's your plan:
            ```json
            {"monday": {"title": " Push ", "exercises": [
                {"name": " Push-ups ", "sets": 3, "measure": "reps", "amount": 12},
                {"name": "Plank", "sets": 14, "measure": "seconds", "amount": 47},
                {"name": "push-ups", "sets": 1, "measure": "reps", "amount": 1},
                {"name": "Burpees", "sets": 2, "reps": 500},
                {"name": "Wall Sit", "sets": 2, "seconds": 40}
            ]},
             "wednesday": {"title": "Rest", "exercises": []},
             "notes": ["Steps aren't tracked, so I left them out.", " "]}
            ```
            Let me know if you want changes!
        """.trimIndent()
        val draft = ClaudeHandoff.readAnswer(reply)!!
        assertEquals(
            DayPlan(
                "Push",
                listOf(
                    Exercise("Push-ups", 3, Target.Reps(12)),
                    Exercise("Plank", 10, Target.Seconds(45)),
                    Exercise("Burpees", 2, Target.Reps(100)),
                    Exercise("Wall Sit", 2, Target.Seconds(40)),
                ),
            ),
            draft.plan.forDay(DayOfWeek.MONDAY),
        )
        assertEquals(setOf(DayOfWeek.MONDAY), draft.plan.days.keys)
        assertEquals(listOf("Steps aren't tracked, so I left them out."), draft.notes)
    }

    @Test
    fun `anything that isn't a plan is ignored`() {
        assertNull(ClaudeHandoff.readAnswer("https://example.com"))
        assertNull(ClaudeHandoff.readAnswer("""{"name": "not a plan"}"""))
        assertNull(ClaudeHandoff.readAnswer("{broken"))
    }
}

package com.kartikey.ares.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import com.kartikey.ares.UiState
import com.kartikey.ares.data.WorkoutLog
import com.kartikey.ares.data.history
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Renders each screen on a phone-sized display, checks the basics work, and saves a
 * picture of it to app/build/screenshots for a look.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private val thursday = LocalDate.of(2026, 12, 17)
    private val log: WorkoutLog = mapOf(
        thursday.toString() to mapOf("Band Squat" to setOf(1, 2, 3), "Band Chest Press" to setOf(1)),
        "2026-12-15" to mapOf("Band Row" to setOf(1, 2, 3), "Band Face Pull" to setOf(1, 2), "Dead Bug" to setOf(1, 2, 3)),
    )
    private val padding = PaddingValues(start = 13.dp, end = 13.dp, top = 20.dp, bottom = 35.dp)

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        AresTheme { Box(Modifier.fillMaxSize().background(AresColors.Background)) { content() } }
    }

    private fun workout(state: UiState, onToggle: (String, Int) -> Unit = { _, _ -> }, onSwipe: (Int) -> Unit = {}) = show {
        WorkoutScreen(
            state = state,
            log = log,
            accent = AresColors.accentFor(state.selectedDay),
            contentPadding = padding,
            onShowHistory = {},
            onChangeWeek = {},
            onSelectDay = {},
            onSwipeDay = onSwipe,
            onToggleSet = onToggle,
        )
    }

    @Test
    fun `today's workout shows progress and sets can be ticked`() {
        var toggled: Pair<String, Int>? = null
        workout(UiState(today = thursday, weekOffset = 0, selectedDay = DayOfWeek.THURSDAY), onToggle = { e, s -> toggled = e to s })

        compose.onNodeWithText("Full Body + Core").assertExists()
        compose.onNodeWithText("13%").assertExists() // 4 of 30 sets
        compose.onNodeWithText("14 Dec – 20 Dec").assertExists()
        save("workout-today")

        compose.onNodeWithContentDescription("Band Lat Pulldown set 2, not done").performClick()
        assertEquals("Band Lat Pulldown" to 2, toggled)
    }

    @Test
    fun `other days are read-only`() {
        workout(UiState(today = thursday, weekOffset = 0, selectedDay = DayOfWeek.TUESDAY))
        compose.onNodeWithText("Pull + Core").assertExists()
        compose.onNodeWithContentDescription("Band Row set 1, done").assertIsNotEnabled()
        save("workout-past-day")
    }

    @Test
    fun `swiping left moves to the next day`() {
        var swiped = 0
        workout(UiState(today = thursday, weekOffset = 0, selectedDay = DayOfWeek.THURSDAY), onSwipe = { swiped = it })
        compose.onRoot().performTouchInput { swipeLeft() }
        assertEquals(1, swiped)
    }

    @Test
    fun `rest day shows the walk`() {
        workout(UiState(today = thursday, weekOffset = 0, selectedDay = DayOfWeek.SATURDAY))
        compose.onNodeWithText("Rest Day").assertExists()
        compose.onNodeWithText("10,000 steps").assertExists()
        save("workout-rest-day")
    }

    @Test
    fun `history lists logged days newest first`() {
        show {
            HistoryScreen(
                days = log.history(),
                accent = AresColors.accentFor(DayOfWeek.THURSDAY),
                accountLabel = "Alex · alex@example.com",
                contentPadding = padding,
                onBack = {}, onImport = {}, onSignOut = {},
            )
        }
        compose.onNodeWithText("Workout History").assertExists()
        compose.onNodeWithText("Band Face Pull").assertExists()
        compose.onNodeWithText("Import old history").assertExists()
        save("history")
    }

    @Test
    fun `empty history explains what to do`() {
        show {
            HistoryScreen(
                days = emptyList(),
                accent = AresColors.Brand,
                accountLabel = "alex@example.com",
                contentPadding = padding,
                onBack = {}, onImport = {}, onSignOut = {},
            )
        }
        compose.onNodeWithText("No workouts logged yet").assertExists()
        save("history-empty")
    }

    @Test
    fun `sign in screen`() {
        var clicked = false
        show { SignInScreen(configured = true, busy = false, error = null, contentPadding = padding, onSignIn = { clicked = true }) }
        compose.onNodeWithText("Continue with Google").performClick()
        assertEquals(true, clicked)
        save("sign-in")
    }

    @Test
    fun `sign in screen without Firebase setup`() {
        show { SignInScreen(configured = false, busy = false, error = null, contentPadding = padding, onSignIn = {}) }
        compose.onNodeWithText("Continue with Google").assertDoesNotExist()
        save("sign-in-not-configured")
    }

    private fun save(name: String) {
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}

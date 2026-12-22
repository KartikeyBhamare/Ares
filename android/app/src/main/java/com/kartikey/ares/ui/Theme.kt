package com.kartikey.ares.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import java.time.DayOfWeek

/** The colours of the original Ares design. */
object AresColors {
    val Background = Color(0xFF08090B)
    val Surface = Color(0xFF111318)
    val Surface2 = Color(0xFF171A20)
    val Line = Color(0xFF292D36)
    val Text = Color(0xFFF5F7FA)
    val Muted = Color(0xFF8E96A3)
    /** Text on top of an accent colour. */
    val OnAccent = Color(0xFF10120D)
    val Error = Color(0xFFFF6B60)
    /** Brand lime, used before a day is chosen (sign-in). */
    val Brand = Color(0xFFD7FF45)

    fun accentFor(day: DayOfWeek): Color = when (day) {
        DayOfWeek.MONDAY -> Color(0xFFFF3B30)
        DayOfWeek.TUESDAY -> Color(0xFF14C8C4)
        DayOfWeek.WEDNESDAY -> Color(0xFF34C759)
        DayOfWeek.THURSDAY -> Color(0xFFA855F7)
        DayOfWeek.FRIDAY -> Color(0xFFFF9500)
        DayOfWeek.SATURDAY -> Color(0xFF3B82F6)
        DayOfWeek.SUNDAY -> Color(0xFFEC4899)
    }
}

@Composable
fun AresTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = AresColors.Brand,
            onPrimary = AresColors.OnAccent,
            background = AresColors.Background,
            onBackground = AresColors.Text,
            surface = AresColors.Surface,
            onSurface = AresColors.Text,
            surfaceVariant = AresColors.Surface2,
            onSurfaceVariant = AresColors.Muted,
            outline = AresColors.Line,
        ),
        content = content,
    )
}

package com.kartikey.ares.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.kartikey.ares.R
import java.time.DayOfWeek

/**
 * Ares colours: near-black surfaces with one bright "volt" accent for everything you act on, and a
 * colour per kind of workout for the day's banner. Background and Volt match the app icon.
 */
object AresColors {
    val Background = Color(0xFF0E1014)
    val Surface = Color(0xFF171A1F)
    val Surface2 = Color(0xFF21252C)
    val Line = Color(0xFF2C313A)
    val Text = Color(0xFFF5F6F8)
    val Muted = Color(0xFF8E96A4)
    val Faint = Color(0xFF5D6472)
    val Volt = Color(0xFFD4FF3A)
    /** Text and icons on top of [Volt]. */
    val OnVolt = Color(0xFF0E1014)
    /** Streaks. */
    val Fire = Color(0xFFFF7A2F)
    val Error = Color(0xFFFF6B60)

    /** The banner colour for a day's kind of workout. */
    fun focusColor(day: DayOfWeek): Color = when (day) {
        DayOfWeek.MONDAY -> Color(0xFFFF5A3C) // push
        DayOfWeek.TUESDAY -> Color(0xFF3D8BFF) // pull
        DayOfWeek.WEDNESDAY -> Color(0xFF22C873) // legs
        DayOfWeek.THURSDAY, DayOfWeek.FRIDAY -> Color(0xFF9A5CFF) // full body
        DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> Color(0xFF16B4D8) // rest
    }
}

object AresFonts {
    /** Barlow Condensed: headings and numbers. */
    val Display = FontFamily(
        Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
        Font(R.font.barlow_condensed_bold, FontWeight.Bold),
        Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold),
    )

    /** Barlow: everything else. */
    val Body = FontFamily(
        Font(R.font.barlow_regular, FontWeight.Normal),
        Font(R.font.barlow_medium, FontWeight.Medium),
        Font(R.font.barlow_semibold, FontWeight.SemiBold),
        Font(R.font.barlow_bold, FontWeight.Bold),
    )
}

/** The text styles used across the app. */
object AresType {
    /** Big uppercase titles, e.g. the day's workout. */
    val Hero = TextStyle(fontFamily = AresFonts.Display, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, lineHeight = 0.92.em)
    val Headline = TextStyle(fontFamily = AresFonts.Display, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 1.em)
    /** Numbers in stats, set buttons and timers. */
    val Number = TextStyle(fontFamily = AresFonts.Display, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 1.em)
    val Title = TextStyle(fontFamily = AresFonts.Body, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 1.22.em)
    val Body = TextStyle(fontFamily = AresFonts.Body, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 1.35.em)
    val Small = TextStyle(fontFamily = AresFonts.Body, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 1.3.em)
    /** Small uppercase labels. */
    val Label = TextStyle(fontFamily = AresFonts.Body, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 1.2.em, letterSpacing = 1.2.sp)
    val Button = TextStyle(fontFamily = AresFonts.Body, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 1.2.em)
}

private val typography = Typography().run {
    fun TextStyle.body() = copy(fontFamily = AresFonts.Body, letterSpacing = 0.sp)
    fun TextStyle.display() = copy(fontFamily = AresFonts.Display, letterSpacing = 0.sp)
    Typography(
        displayLarge = displayLarge.display(),
        displayMedium = displayMedium.display(),
        displaySmall = displaySmall.display(),
        headlineLarge = headlineLarge.display(),
        headlineMedium = headlineMedium.display(),
        headlineSmall = headlineSmall.display(),
        titleLarge = titleLarge.body(),
        titleMedium = titleMedium.body(),
        titleSmall = titleSmall.body(),
        // Material blends these slots into each other (a text field's label shrinks from
        // bodyLarge to bodySmall), which fails if their units differ, so keep Material's sizes.
        bodyLarge = bodyLarge.body().copy(fontSize = AresType.Body.fontSize),
        bodyMedium = bodyMedium.body(),
        bodySmall = bodySmall.body(),
        labelLarge = labelLarge.body(),
        labelMedium = labelMedium.body(),
        labelSmall = labelSmall.body(),
    )
}

@Composable
fun AresTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = AresColors.Volt,
            onPrimary = AresColors.OnVolt,
            background = AresColors.Background,
            onBackground = AresColors.Text,
            surface = AresColors.Surface,
            onSurface = AresColors.Text,
            surfaceVariant = AresColors.Surface2,
            onSurfaceVariant = AresColors.Muted,
            surfaceContainerLow = AresColors.Surface,
            outline = AresColors.Line,
            error = AresColors.Error,
        ),
        typography = typography,
        content = content,
    )
}

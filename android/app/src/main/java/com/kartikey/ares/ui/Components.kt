package com.kartikey.ares.ui

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartikey.ares.Haptics
import com.kartikey.ares.data.Band
import kotlinx.coroutines.delay

/** The rounded card most content sits on. */
fun Modifier.card(color: Color = AresColors.Surface, radius: Dp = 22.dp): Modifier =
    clip(RoundedCornerShape(radius)).background(color)

/** A small uppercase heading above a group of cards, with optional text on the right. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp, start = 4.dp, end = 4.dp)) {
        Text(text.uppercase(), style = AresType.Label, color = AresColors.Muted, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = AresType.Label, color = AresColors.Muted)
    }
}

/** A tick mark, drawn up to [progress] (0 to 1) so it can animate in. */
@Composable
fun CheckMark(color: Color, modifier: Modifier, progress: Float = 1f, strokeWidth: Dp = 5.dp) {
    Canvas(modifier) {
        val a = Offset(size.width * 0.27f, size.height * 0.53f)
        val b = Offset(size.width * 0.43f, size.height * 0.69f)
        val c = Offset(size.width * 0.75f, size.height * 0.35f)
        val first = (b - a).getDistance()
        val second = (c - b).getDistance()
        val drawn = (first + second) * progress.coerceIn(0f, 1f)
        val w = strokeWidth.toPx()
        if (drawn <= 0f) return@Canvas
        drawLine(color, a, a + (b - a) * (drawn / first).coerceAtMost(1f), w, StrokeCap.Round)
        if (drawn > first) drawLine(color, b, b + (c - b) * ((drawn - first) / second), w, StrokeCap.Round)
    }
}

/** A ring that fills smoothly to [fraction] (0 to 1). */
@Composable
fun Ring(
    fraction: Float,
    color: Color,
    track: Color,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    width: Dp = 7.dp,
    animate: Boolean = true,
    content: @Composable () -> Unit = {},
) {
    val shown = if (animate) animateFloatAsState(fraction, tween(600), label = "ring").value else fraction
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = width.toPx()
            val arc = Size(this.size.width - w, this.size.height - w)
            val topLeft = Offset(w / 2, w / 2)
            drawArc(track, 0f, 360f, false, topLeft, arc, style = Stroke(w))
            if (shown > 0f) drawArc(color, -90f, 360f * shown.coerceAtMost(1f), false, topLeft, arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

/** A filled (primary) or quiet button. */
@Composable
fun AresButton(
    label: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    /** Background of a quiet button. */
    color: Color = AresColors.Surface2,
    enabled: Boolean = true,
    padding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    style: TextStyle = AresType.Button,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(16.dp))
            .background(if (primary) AresColors.Volt else color)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(padding),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = style, color = if (primary) AresColors.OnVolt else AresColors.Text) }
}

/** "🔥 4" style streak badge. */
@Composable
fun StreakChip(streak: Int, modifier: Modifier = Modifier, large: Boolean = false) {
    Row(
        modifier
            .semantics(mergeDescendants = true) { contentDescription = "$streak-day streak" }
            .clip(RoundedCornerShape(99.dp))
            .background(AresColors.Fire.copy(alpha = 0.16f))
            .padding(start = if (large) 12.dp else 9.dp, end = if (large) 14.dp else 11.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(AresIcons.Flame, contentDescription = null, tint = AresColors.Fire, modifier = Modifier.size(if (large) 20.dp else 16.dp))
        Text(
            if (large) "$streak-day streak" else "$streak",
            style = if (large) AresType.Title.copy(fontSize = 15.sp) else AresType.Number.copy(fontSize = 17.sp),
            color = AresColors.Fire,
        )
    }
}

/** A band colour swatch; dark bands get a light rim so they show on the dark theme. */
@Composable
fun BandSwatch(band: Band, modifier: Modifier = Modifier, ring: Color? = null) {
    Box(
        modifier
            .clip(CircleShape)
            .background(Color(band.argb))
            .border(
                if (ring != null) 1.5.dp else 1.dp,
                ring ?: Color.White.copy(alpha = if (band == Band.BLACK) 0.4f else 0.15f),
                CircleShape,
            ),
    )
}

/** "1:05" from seconds. */
fun formatClock(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)

/** The current [SystemClock.elapsedRealtime], refreshed several times a second, for countdowns. */
@Composable
fun rememberElapsedRealtime(): Long {
    val now by produceState(SystemClock.elapsedRealtime()) {
        while (true) {
            value = SystemClock.elapsedRealtime()
            delay(100)
        }
    }
    return now
}

/** A tap's vibration, as the phone's own short click (see [Haptics]). */
@Composable
internal fun rememberHaptic(feel: Haptics.Feel = Haptics.Feel.Tap): () -> Unit {
    val context = LocalContext.current
    val haptics = remember(context) { Haptics(context) }
    return remember(haptics, feel) { { haptics.feel(feel) } }
}

/** The app's notices ("Your new plan is in…"), styled like its cards instead of Material's grey bar. */
@Composable
fun AresSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier.padding(horizontal = 16.dp)) { data ->
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(AresColors.Surface2)
                .border(1.dp, AresColors.Line, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(AresColors.Volt))
            Text(data.visuals.message, style = AresType.Body, color = AresColors.Text, modifier = Modifier.weight(1f).padding(start = 12.dp))
        }
    }
}

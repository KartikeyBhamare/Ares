package com.kartikey.ares.ui

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartikey.ares.data.Band
import kotlinx.coroutines.delay

/** The raised square tile the logo and the history button sit in. */
@Composable
fun Tile(modifier: Modifier = Modifier, size: Dp = 46.dp, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier
            .size(size)
            .shadow(10.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF1B1D22), Color(0xFF0D0F13))))
            .border(1.dp, Color(0xFF343842), shape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** The Ares dumbbell, drawn on a 32×32 grid like the original SVG. */
@Composable
fun DumbbellIcon(color: Color, modifier: Modifier = Modifier.size(28.dp)) {
    Canvas(modifier) {
        val u = size.width / 32f
        fun bar(x: Float, y: Float, w: Float, h: Float) =
            drawRoundRect(color, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(1.5f * u))
        bar(4f, 11f, 4f, 10f)
        bar(24f, 11f, 4f, 10f)
        bar(8f, 9f, 3.5f, 14f)
        bar(20.5f, 9f, 3.5f, 14f)
        drawLine(color, Offset(11f * u, 16f * u), Offset(21f * u, 16f * u), 3.5f * u, StrokeCap.Round)
    }
}

/** A calendar outline, drawn on a 24×24 grid like the original SVG. */
@Composable
fun CalendarIcon(color: Color, modifier: Modifier = Modifier.size(28.dp)) {
    Canvas(modifier) {
        val u = size.width / 24f
        val stroke = 1.8f * u
        drawRoundRect(color, Offset(3.5f * u, 5f * u), Size(17f * u, 16f * u), CornerRadius(2.5f * u), style = Stroke(stroke))
        line(color, 7.5f, 3.5f, 7.5f, 7f, u, stroke)
        line(color, 16.5f, 3.5f, 16.5f, 7f, u, stroke)
        line(color, 3.5f, 9f, 20.5f, 9f, u, stroke)
        for (x in listOf(7f, 12f, 17f)) for (y in listOf(12.5f, 16.5f)) {
            drawCircle(color, stroke * 0.6f, Offset(x * u, y * u))
        }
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

private fun DrawScope.line(color: Color, x1: Float, y1: Float, x2: Float, y2: Float, u: Float, width: Float) =
    drawLine(color, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), width, StrokeCap.Round)

/** The circular progress meter on the day summary; fills smoothly and shows a tick at 100%. */
@Composable
fun ProgressRing(percent: Int, accent: Color, modifier: Modifier = Modifier, size: Dp = 70.dp) {
    val shown by animateFloatAsState(percent / 100f, tween(600), label = "ring")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val width = 7.dp.toPx()
            val inset = width / 2
            val arcSize = Size(this.size.width - width, this.size.height - width)
            drawArc(AresColors.Surface2, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(width))
            drawArc(accent, -90f, 360f * shown, false, Offset(inset, inset), arcSize, style = Stroke(width, cap = StrokeCap.Round))
        }
        if (percent >= 100) {
            CheckMark(accent, Modifier.size(size * 0.62f), strokeWidth = 4.dp)
        } else {
            Text("$percent%", color = AresColors.Text, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

/** A filled or quiet rounded button used across the app. */
@Composable
fun PillButton(
    label: String,
    modifier: Modifier = Modifier,
    background: Color = AresColors.Surface2,
    contentColor: Color = AresColors.Text,
    padding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    onClick: () -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(padding),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = contentColor, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
}

/** A band colour swatch; dark bands get a light rim so they show on the dark theme. */
@Composable
fun BandSwatch(band: Band, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(CircleShape)
            .background(Color(band.argb))
            .border(1.dp, Color.White.copy(alpha = if (band == Band.BLACK) 0.35f else 0.12f), CircleShape),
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

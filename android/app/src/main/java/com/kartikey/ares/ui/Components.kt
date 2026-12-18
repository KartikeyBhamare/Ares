package com.kartikey.ares.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text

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

private fun DrawScope.line(color: Color, x1: Float, y1: Float, x2: Float, y2: Float, u: Float, width: Float) =
    drawLine(color, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), width, StrokeCap.Round)

/** The circular progress meter on the day summary. */
@Composable
fun ProgressRing(percent: Int, accent: Color, modifier: Modifier = Modifier, size: Dp = 70.dp) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val width = 7.dp.toPx()
            val inset = width / 2
            val arcSize = Size(this.size.width - width, this.size.height - width)
            drawArc(AresColors.Surface2, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(width))
            drawArc(accent, -90f, 360f * percent / 100f, false, Offset(inset, inset), arcSize, style = Stroke(width))
        }
        Text("$percent%", color = AresColors.Text, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
    }
}

/** A short, firm buzz when a set is ticked (60 ms, as in the old app). */
fun Context.setTickVibration() {
    val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        getSystemService(Vibrator::class.java)
    }
    if (vibrator?.hasVibrator() != true) return
    vibrator.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
}

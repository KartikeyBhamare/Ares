package com.kartikey.ares.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartikey.ares.ActiveTimer
import com.kartikey.ares.WorkoutActions
import kotlin.math.ceil

/** The countdown card at the bottom: rest between sets, or a timed set in progress. */
@Composable
fun TimerDock(timer: ActiveTimer?, accent: Color, actions: WorkoutActions, modifier: Modifier = Modifier) {
    // Keep the last timer's content while the card slides away.
    var shown by remember { mutableStateOf(timer) }
    if (timer != null) shown = timer

    AnimatedVisibility(
        visible = timer != null,
        modifier = modifier.widthIn(max = 620.dp),
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        val t = shown ?: return@AnimatedVisibility
        val now = rememberElapsedRealtime()
        val total = (t.endsAt - t.startedAt).coerceAtLeast(1)
        val leftMillis = (t.endsAt - now).coerceIn(0, total)
        val left = ceil(leftMillis / 1000.0).toInt()
        val shape = RoundedCornerShape(22.dp)

        Column(
            Modifier
                .fillMaxWidth()
                .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(shape)
                .background(AresColors.Surface2)
                .border(1.dp, AresColors.Line, shape)
                .padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        when (t) {
                            is ActiveTimer.Rest -> "REST"
                            is ActiveTimer.Work -> "${t.exercise.uppercase()} · SET ${t.set}"
                        },
                        color = AresColors.Muted,
                        fontSize = 12.sp,
                        letterSpacing = 1.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        formatClock(left),
                        color = if (t is ActiveTimer.Work) accent else AresColors.Text,
                        fontSize = 34.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val small = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
                    when (t) {
                        is ActiveTimer.Rest -> {
                            PillButton("+15 s", padding = small, onClick = actions::addRestTime)
                            PillButton("Skip", padding = small, onClick = actions::stopTimer)
                        }
                        is ActiveTimer.Work -> {
                            PillButton("Cancel", padding = small, onClick = actions::stopTimer)
                            PillButton("Done", padding = small, background = accent, contentColor = AresColors.OnAccent, onClick = actions::finishWorkEarly)
                        }
                    }
                }
            }
            // Drains as time runs out.
            Box(
                Modifier
                    .padding(top = 12.dp, end = 6.dp)
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(AresColors.Line),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(leftMillis.toFloat() / total)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(99.dp))
                        .background(accent),
                )
            }
        }
    }
}

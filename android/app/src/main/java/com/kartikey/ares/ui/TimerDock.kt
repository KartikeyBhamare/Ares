package com.kartikey.ares.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartikey.ares.ActiveTimer
import com.kartikey.ares.WorkoutActions
import kotlin.math.ceil

/** The countdown card at the bottom: rest between sets, or a timed set in progress. */
@Composable
fun TimerDock(timer: ActiveTimer?, actions: WorkoutActions, modifier: Modifier = Modifier) {
    val tap = rememberHaptic()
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
        val working = t is ActiveTimer.Work
        val shape = RoundedCornerShape(26.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .shadow(24.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(shape)
                .background(AresColors.Surface2)
                .border(1.dp, AresColors.Line, shape)
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Drains as time runs out.
            Ring(leftMillis.toFloat() / total, AresColors.Volt, AresColors.Line, size = 56.dp, width = 5.dp, animate = false) {
                Icon(
                    if (working) AresIcons.Flame else AresIcons.Timer,
                    contentDescription = null,
                    tint = if (working) AresColors.Volt else AresColors.Muted,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                Text(
                    when (t) {
                        is ActiveTimer.Rest -> "REST"
                        is ActiveTimer.Work -> "${t.exercise.uppercase()} · SET ${t.set}"
                    },
                    style = AresType.Label,
                    color = AresColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    formatClock(left),
                    style = AresType.Headline.copy(fontSize = 36.sp),
                    color = if (working) AresColors.Volt else AresColors.Text,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val small = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                when (t) {
                    is ActiveTimer.Rest -> {
                        AresButton("+15 s", padding = small, color = AresColors.Line) {
                            tap()
                            actions.addRestTime()
                        }
                        AresButton("Skip", padding = small, primary = true, onClick = actions::stopTimer)
                    }
                    is ActiveTimer.Work -> {
                        AresButton("Cancel", padding = small, color = AresColors.Line, onClick = actions::stopTimer)
                        AresButton("Done", padding = small, primary = true, onClick = actions::finishWorkEarly)
                    }
                }
            }
        }
    }
}

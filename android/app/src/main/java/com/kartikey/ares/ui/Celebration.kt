package com.kartikey.ares.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartikey.ares.Celebration

/** Shown when the last set of the day is ticked. Tap anywhere to close. */
@Composable
fun CelebrationOverlay(celebration: Celebration?, onDismiss: () -> Unit) {
    var shown by remember { mutableStateOf(celebration) }
    if (celebration != null) shown = celebration
    AnimatedVisibility(celebration != null, enter = fadeIn(), exit = fadeOut()) {
        val c = shown ?: return@AnimatedVisibility
        val check = remember { Animatable(0f) }
        LaunchedEffect(transition.targetState == EnterExitState.Visible) {
            check.snapTo(0f)
            check.animateTo(1f, tween(durationMillis = 450, delayMillis = 200))
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(AresColors.Background.copy(alpha = 0.94f))
                .background(Brush.radialGradient(listOf(AresColors.Volt.copy(alpha = 0.22f), Color.Transparent), radius = 900f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .padding(28.dp)
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .animateEnterExit(enter = scaleIn(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.8f)),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(124.dp).clip(CircleShape).background(AresColors.Volt), contentAlignment = Alignment.Center) {
                    CheckMark(AresColors.OnVolt, Modifier.size(124.dp), progress = check.value, strokeWidth = 9.dp)
                }
                Text(
                    "WORKOUT\nCOMPLETE",
                    style = AresType.Hero.copy(fontSize = 52.sp),
                    color = AresColors.Text,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 26.dp),
                )
                Text(c.title, style = AresType.Title, color = AresColors.Muted, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.padding(top = 26.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigStat("${c.sets}", "Sets done", Modifier.weight(1f))
                    if (c.streak > 0) BigStat("${c.streak}", "Day streak", Modifier.weight(1f), AresColors.Fire)
                }
                AresButton("Nice", Modifier.padding(top = 26.dp).fillMaxWidth(), primary = true, onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun BigStat(value: String, label: String, modifier: Modifier, color: Color = AresColors.Volt) {
    Column(
        modifier.card(radius = 20.dp).padding(vertical = 16.dp).semantics(mergeDescendants = true) { contentDescription = "$value $label" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = AresType.Headline.copy(fontSize = 38.sp), color = color)
        Text(label.uppercase(), style = AresType.Label, color = AresColors.Muted, modifier = Modifier.padding(top = 4.dp))
    }
}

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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartikey.ares.Celebration

/** Shown when the last set of the day is ticked. Tap anywhere to close. */
@Composable
fun CelebrationOverlay(celebration: Celebration?, accent: Color, onDismiss: () -> Unit) {
    var shown by remember { mutableStateOf(celebration) }
    if (celebration != null) shown = celebration

    AnimatedVisibility(celebration != null, enter = fadeIn(), exit = fadeOut()) {
        val c = shown ?: return@AnimatedVisibility
        val check = remember { Animatable(0f) }
        LaunchedEffect(transition.targetState == EnterExitState.Visible) {
            check.snapTo(0f)
            check.animateTo(1f, tween(durationMillis = 450, delayMillis = 150))
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .padding(28.dp)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .animateEnterExit(enter = scaleIn(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.8f))
                    .clip(RoundedCornerShape(28.dp))
                    .background(AresColors.Surface)
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(96.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                    CheckMark(AresColors.OnAccent, Modifier.size(96.dp), progress = check.value, strokeWidth = 7.dp)
                }
                Text("Workout complete", color = AresColors.Text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 20.dp))
                Text(
                    "${c.title} · ${c.sets} sets",
                    color = AresColors.Muted,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (c.streak > 0) StreakPill(c.streak, accent, Modifier.padding(top = 14.dp))
                PillButton(
                    "Nice",
                    modifier = Modifier.padding(top = 22.dp).fillMaxWidth(),
                    background = accent,
                    contentColor = AresColors.OnAccent,
                    onClick = onDismiss,
                )
            }
        }
    }
}

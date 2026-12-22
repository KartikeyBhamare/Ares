package com.kartikey.ares.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Shown when the app has Firebase set up and nobody is signed in. */
@Composable
fun SignInScreen(busy: Boolean, error: String?, insets: PaddingValues, onSignIn: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(AresColors.Volt.copy(alpha = 0.16f), Color.Transparent), radius = 1100f)),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(insets)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            Icon(AresIcons.Mark, contentDescription = null, tint = AresColors.Volt, modifier = Modifier.size(150.dp))
            Text("ARES", style = AresType.Hero.copy(fontSize = 64.sp, letterSpacing = 8.sp), color = AresColors.Text)
            Text(
                "BAND TRAINING · EVERY SET COUNTS",
                style = AresType.Label,
                color = AresColors.Volt,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(Modifier.padding(top = 30.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Feature(AresIcons.Timer, "Rest timer")
                Feature(AresIcons.Flame, "Streaks")
                Feature(AresIcons.Progress, "Progress")
            }
            Spacer(Modifier.weight(1f))
            Text(
                "Sign in to keep your workouts in your account, safe across phones and reinstalls.",
                style = AresType.Body,
                color = AresColors.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 16.dp),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(AresColors.Volt)
                    .clickable(enabled = !busy, role = Role.Button, onClick = onSignIn),
                contentAlignment = Alignment.Center,
            ) {
                if (busy) {
                    CircularProgressIndicator(color = AresColors.OnVolt, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                } else {
                    Text("Continue with Google", style = AresType.Button.copy(fontSize = 16.sp), color = AresColors.OnVolt)
                }
            }
            if (error != null) {
                Text(error, style = AresType.Small, color = AresColors.Error, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
            }
        }
    }
}

@Composable
private fun Feature(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Row(
        Modifier.clip(RoundedCornerShape(99.dp)).background(AresColors.Surface).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = AresColors.Volt, modifier = Modifier.size(16.dp))
        Text(label, style = AresType.Small, color = AresColors.Text, modifier = Modifier.padding(start = 6.dp))
    }
}

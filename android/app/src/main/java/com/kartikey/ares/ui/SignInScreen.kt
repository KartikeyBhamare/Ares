package com.kartikey.ares.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * @param configured false when the build has no Firebase setup, so signing in can't work.
 */
@Composable
fun SignInScreen(
    configured: Boolean,
    busy: Boolean,
    error: String?,
    contentPadding: PaddingValues,
    onSignIn: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Tile(size = 84.dp) { DumbbellIcon(AresColors.Brand, Modifier.size(52.dp)) }
        Text("Ares", color = AresColors.Text, fontSize = 34.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
        Text(
            if (configured) {
                "Sign in to keep your workouts in your account, safe across phones and reinstalls."
            } else {
                "This build has no Firebase setup yet, so it can't sign in or save workouts. Add google-services.json and rebuild."
            },
            color = AresColors.Muted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 28.dp),
        )
        if (configured) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(AresColors.Brand)
                    .clickable(enabled = !busy, role = Role.Button, onClick = onSignIn),
                contentAlignment = Alignment.Center,
            ) {
                if (busy) {
                    CircularProgressIndicator(color = AresColors.OnAccent, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                } else {
                    Text("Continue with Google", color = AresColors.OnAccent, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        if (error != null) {
            Text(error, color = AresColors.Error, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
        }
    }
}

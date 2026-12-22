package com.kartikey.ares.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartikey.ares.data.WeeklyPlan
import com.kartikey.ares.data.WorkoutLog
import com.kartikey.ares.data.activeDays
import com.kartikey.ares.data.setCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Where workouts are kept, as shown on the account card. */
sealed interface Account {
    /** No Firebase in this build yet. */
    data object ThisPhone : Account

    data class Google(val label: String, val photoUrl: String? = null) : Account
}

/**
 * The account, what's saved, and the app version.
 *
 * @param log null while loading.
 * @param insets the system bar insets plus the bottom navigation bar; the screen adds its own margins.
 */
@Composable
fun SettingsScreen(
    log: WorkoutLog?,
    plan: WeeklyPlan,
    account: Account,
    insets: PaddingValues,
    onBuildPlan: () -> Unit,
    onDeleteHistory: () -> Unit,
    onSignOut: () -> Unit,
) {
    val direction = LocalLayoutDirection.current
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = insets.calculateStartPadding(direction) + 16.dp,
                end = insets.calculateEndPadding(direction) + 16.dp,
                top = insets.calculateTopPadding() + 18.dp,
                bottom = insets.calculateBottomPadding() + 24.dp,
            ),
    ) {
        Text("YOUR ARES", style = AresType.Label, color = AresColors.Muted, modifier = Modifier.padding(start = 2.dp))
        Text("SETTINGS", style = AresType.Headline.copy(fontSize = 38.sp), color = AresColors.Text, modifier = Modifier.padding(top = 2.dp, bottom = 14.dp))
        AccountCard(account, onSignOut)
        DataCard(log, plan, account, onBuildPlan, onDeleteHistory)
        AboutCard()
    }
}

@Composable
private fun AccountCard(account: Account, onSignOut: () -> Unit) {
    SectionLabel("Account")
    Column(Modifier.fillMaxWidth().card().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(CircleShape).background(AresColors.Surface2), contentAlignment = Alignment.Center) {
                when (account) {
                    Account.ThisPhone -> Icon(AresIcons.Phone, contentDescription = null, tint = AresColors.Muted, modifier = Modifier.size(20.dp))
                    is Account.Google -> ProfilePhoto(account.photoUrl) {
                        Text(account.label.take(1).uppercase(), style = AresType.Number, color = AresColors.Volt)
                    }
                }
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                when (account) {
                    Account.ThisPhone -> {
                        Text("Saved on this phone", style = AresType.Title, color = AresColors.Text)
                        Text(
                            "Google sign-in arrives once Firebase is set up; everything here moves into your account then.",
                            style = AresType.Small,
                            color = AresColors.Muted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    is Account.Google -> {
                        Text(account.label, style = AresType.Title, color = AresColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("Synced to your Google account", style = AresType.Small, color = AresColors.Muted, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
        if (account is Account.Google) {
            AresButton("Sign out", Modifier.fillMaxWidth().padding(top = 14.dp), onClick = onSignOut)
        }
    }
}

@Composable
private fun DataCard(log: WorkoutLog?, plan: WeeklyPlan, account: Account, onBuildPlan: () -> Unit, onDeleteHistory: () -> Unit) {
    val confirm = rememberHaptic(HapticFeedbackType.Confirm)
    var confirming by remember { mutableStateOf(false) }
    val workouts = log?.activeDays() ?: 0
    val sets = log?.setCount() ?: 0
    val plannedDays = plan.days.values.count { !it.isRest }
    val exercises = plan.days.values.sumOf { it.exercises.size }
    SectionLabel("Your data")
    Column(Modifier.fillMaxWidth().card().padding(horizontal = 16.dp)) {
        InfoRow(
            title = "Weekly plan",
            detail = if (exercises == 0) "Nothing planned yet. Add exercises on the Workout tab." else
                "${plural(exercises, "exercise")} across ${plural(plannedDays, "day")}. Edit it on the Workout tab.",
        )
        AresButton(
            if (exercises == 0) "Write your week with Claude" else "Rewrite it with Claude",
            Modifier.fillMaxWidth().padding(bottom = 16.dp),
            primary = exercises == 0,
            onClick = onBuildPlan,
        )
        HorizontalDivider(color = AresColors.Line, thickness = 1.dp)
        InfoRow(
            title = "Workout history",
            detail = when {
                log == null -> "Loading…"
                sets == 0 -> "Nothing logged yet."
                else -> "${plural(workouts, "workout")}, ${plural(sets, "set")} logged."
            },
        )
        if (sets > 0) {
            AresButton("Delete history", Modifier.fillMaxWidth().padding(bottom = 16.dp), color = AresColors.Surface2) { confirming = true }
        }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            containerColor = AresColors.Surface,
            title = { Text("Delete all workouts?", style = AresType.Title.copy(fontSize = 20.sp), color = AresColors.Text) },
            text = {
                Text(
                    "Every set you've logged is deleted" +
                        (if (account is Account.Google) ", on this phone and in your account" else "") +
                        ". Your weekly plan stays. This can't be undone.",
                    style = AresType.Body,
                    color = AresColors.Muted,
                )
            },
            confirmButton = {
                DialogButton("Delete", AresColors.Error) {
                    confirm()
                    confirming = false
                    onDeleteHistory()
                }
            },
            dismissButton = { DialogButton("Cancel", AresColors.Text) { confirming = false } },
        )
    }
}

@Composable
private fun AboutCard() {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    }
    SectionLabel("About")
    Column(Modifier.fillMaxWidth().card().padding(horizontal = 16.dp)) {
        InfoRow(title = "Ares", detail = listOfNotNull(version?.let { "Version $it" }, "Workout tracker").joinToString(" · "))
    }
}

@Composable
private fun InfoRow(title: String, detail: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
        Text(title, style = AresType.Title, color = AresColors.Text)
        Text(detail, style = AresType.Small, color = AresColors.Muted, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun DialogButton(label: String, color: Color, onClick: () -> Unit) {
    Text(
        label,
        style = AresType.Button,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

private fun plural(n: Int, word: String) = "$n $word${if (n == 1) "" else "s"}"

/** The Google account's profile photo; [fallback] (the initial) until it loads, or if it can't. */
@Composable
private fun ProfilePhoto(url: String?, fallback: @Composable () -> Unit) {
    val context = LocalContext.current
    val photo by produceState<ImageBitmap?>(null, url) {
        value = url?.let { withContext(Dispatchers.IO) { loadProfilePhoto(context, it) } }
    }
    val image = photo
    if (image == null) {
        fallback()
    } else {
        Image(image, contentDescription = "Your Google profile photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

/** Downloads the photo once, at a size that stays sharp on the card, and keeps it in the cache. */
private fun loadProfilePhoto(context: Context, url: String): ImageBitmap? = runCatching {
    // Google photo links end in a size, such as "=s96-c"; ask for one twice the card's.
    val sized = url.replace(Regex("=s\\d+(-c)?$"), "=s192-c")
    val file = File(context.cacheDir, "profile-photo-${sized.hashCode()}")
    if (!file.exists()) {
        val connection = URL(sized).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        try {
            if (connection.responseCode != 200) return null
            val bytes = connection.inputStream.use { it.readBytes() }
            file.writeBytes(bytes)
        } finally {
            connection.disconnect()
        }
    }
    BitmapFactory.decodeFile(file.path)?.asImageBitmap()
}.getOrNull()

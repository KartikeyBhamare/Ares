package com.kartikey.ares.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartikey.ares.data.HistoryDay
import com.kartikey.ares.data.describeSets
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Where workouts are kept, as shown on the account card. */
sealed interface Account {
    /** No Firebase in this build yet. */
    data object ThisPhone : Account

    data class Google(val label: String) : Account
}

/**
 * @param insets the system bar insets; the screen adds its own margins.
 */
@Composable
fun HistoryScreen(
    days: List<HistoryDay>?,
    accent: Color,
    account: Account,
    insets: PaddingValues,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onSignOut: () -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val contentPadding = PaddingValues(
        start = insets.calculateStartPadding(direction) + 13.dp,
        end = insets.calculateEndPadding(direction) + 13.dp,
        top = insets.calculateTopPadding() + 20.dp,
        bottom = insets.calculateBottomPadding() + 35.dp,
    )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item {
            Row(Modifier.padding(top = 4.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AresColors.Surface)
                        .clickable(onClickLabel = "Back", role = Role.Button, onClick = onBack)
                        .semantics { contentDescription = "Back" },
                    contentAlignment = Alignment.Center,
                ) { Text("‹", color = accent, fontSize = 28.sp, lineHeight = 28.sp) }
                Column(Modifier.padding(start = 12.dp)) {
                    Text("ARES", color = AresColors.Muted, fontSize = 12.sp, letterSpacing = 1.sp)
                    Text("Workout History", color = AresColors.Text, fontSize = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp)
                }
            }
        }
        when {
            days == null -> item { Note("Loading…") }
            days.isEmpty() -> item { EmptyHistory(accent) }
            else -> items(days, key = { it.date.toString() }) { HistoryCard(it, accent) }
        }
        item { AccountCard(account, accent, onImport, onSignOut) }
    }
}

private val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)

@Composable
private fun HistoryCard(day: HistoryDay, accent: Color) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(AresColors.Surface)
            .padding(horizontal = 16.dp, vertical = 15.dp),
    ) {
        Text(day.date.format(dateFormat), color = AresColors.Text, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 8.dp))
        day.exercises.forEach { item ->
            HorizontalDivider(color = AresColors.Line, thickness = 1.dp)
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(item.exercise, color = AresColors.Text, fontSize = 13.sp)
                    describeSets(item.entries)?.let { Text(it, color = AresColors.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)) }
                }
                Text(
                    "${item.sets} set${if (item.sets == 1) "" else "s"}",
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun EmptyHistory(accent: Color) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(AresColors.Surface)
            .padding(horizontal = 20.dp, vertical = 42.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CalendarIcon(accent, Modifier.padding(bottom = 10.dp).size(38.dp))
        Text("No workouts logged yet", color = AresColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 5.dp))
        Text("Complete a set today and it will appear here.", color = AresColors.Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun AccountCard(account: Account, accent: Color, onImport: () -> Unit, onSignOut: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 18.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(AresColors.Surface)
            .padding(16.dp),
    ) {
        Text("ACCOUNT", color = AresColors.Muted, fontSize = 12.sp, letterSpacing = 1.sp)
        when (account) {
            Account.ThisPhone -> {
                Text("Saved on this phone", color = AresColors.Text, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                Text(
                    "Google sign-in arrives once Firebase is set up; everything here moves into your account then.",
                    color = AresColors.Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
                )
                CardButton("Import old history", accent, Modifier.fillMaxWidth(), onImport)
            }
            is Account.Google -> {
                Text(account.label, color = AresColors.Text, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardButton("Import old history", accent, Modifier.weight(1f), onImport)
                    CardButton("Sign out", AresColors.Text, Modifier.weight(1f), onSignOut)
                }
            }
        }
    }
}

@Composable
private fun CardButton(label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(AresColors.Surface2)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun Note(text: String) {
    Text(text, color = AresColors.Muted, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center)
}

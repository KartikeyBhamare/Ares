package com.kartikey.ares.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartikey.ares.data.DayStatus
import com.kartikey.ares.data.HistoryDay
import com.kartikey.ares.data.Week
import com.kartikey.ares.data.WeeklyPlan
import com.kartikey.ares.data.WorkoutLog
import com.kartikey.ares.data.activeDays
import com.kartikey.ares.data.bestStreak
import com.kartikey.ares.data.completedSets
import com.kartikey.ares.data.describeSets
import com.kartikey.ares.data.history
import com.kartikey.ares.data.setCount
import com.kartikey.ares.data.status
import com.kartikey.ares.data.streak
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Where workouts are kept, as shown on the account card. */
sealed interface Account {
    /** No Firebase in this build yet. */
    data object ThisPhone : Account

    data class Google(val label: String) : Account
}

/**
 * Streaks, totals, this week, a 12-week consistency grid, and every logged day.
 *
 * @param log null while loading.
 * @param insets the system bar insets plus the bottom navigation bar; the screen adds its own margins.
 */
@Composable
fun ProgressScreen(
    log: WorkoutLog?,
    plan: WeeklyPlan,
    today: LocalDate,
    account: Account,
    insets: PaddingValues,
    onDeleteHistory: () -> Unit,
    onSignOut: () -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val contentPadding = PaddingValues(
        start = insets.calculateStartPadding(direction) + 16.dp,
        end = insets.calculateEndPadding(direction) + 16.dp,
        top = insets.calculateTopPadding() + 18.dp,
        bottom = insets.calculateBottomPadding() + 24.dp,
    )
    val days = log?.history(plan)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item {
            Text("YOUR TRAINING", style = AresType.Label, color = AresColors.Muted, modifier = Modifier.padding(start = 2.dp))
            Text("PROGRESS", style = AresType.Headline.copy(fontSize = 38.sp), color = AresColors.Text, modifier = Modifier.padding(top = 2.dp, bottom = 14.dp))
        }
        if (log == null) {
            item { Note("Loading…") }
        } else {
            item { Stats(log, today) }
            item { ThisWeek(log, plan, today) }
            item { Consistency(log, plan, today) }
            item { SectionLabel("Recent workouts", trailing = days?.size?.let { "$it day${if (it == 1) "" else "s"}" }) }
            if (days.isNullOrEmpty()) {
                item { EmptyHistory() }
            } else {
                items(days, key = { it.date.toString() }) { HistoryCard(it, plan) }
            }
        }
        item { AccountCard(account, hasHistory = !days.isNullOrEmpty(), onDeleteHistory, onSignOut) }
    }
}

@Composable
private fun Stats(log: WorkoutLog, today: LocalDate) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(AresIcons.Flame, AresColors.Fire, "${log.streak(today)}", "Day streak", Modifier.weight(1f))
            StatTile(AresIcons.Progress, AresColors.Volt, "${log.bestStreak()}", "Best streak", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(AresIcons.Dumbbell, AresColors.Volt, "${log.activeDays()}", "Workouts", Modifier.weight(1f))
            StatTile(AresIcons.Check, AresColors.Volt, "${log.setCount()}", "Sets logged", Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatTile(icon: ImageVector, tint: Color, value: String, label: String, modifier: Modifier) {
    Column(modifier.card().padding(16.dp).semantics(mergeDescendants = true) { contentDescription = "$value $label" }) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        }
        Text(value, style = AresType.Headline.copy(fontSize = 34.sp), color = AresColors.Text, modifier = Modifier.padding(top = 12.dp))
        Text(label.uppercase(), style = AresType.Label, color = AresColors.Muted, modifier = Modifier.padding(top = 2.dp))
    }
}

/** A bar per day of this week, filled by how much of that day's plan was done. */
@Composable
private fun ThisWeek(log: WorkoutLog, plan: WeeklyPlan, today: LocalDate) {
    val dates = Week.datesOf(today)
    val complete = dates.count { log.status(it, plan.forDay(it.dayOfWeek)) == DayStatus.Complete }
    SectionLabel("This week", trailing = "$complete/7 days complete")
    Row(
        Modifier.fillMaxWidth().card().padding(horizontal = 14.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        dates.forEach { date ->
            val dayPlan = plan.forDay(date.dayOfWeek)
            val fraction = if (dayPlan.totalSets == 0) 0f else log.completedSets(date, dayPlan).toFloat() / dayPlan.totalSets
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(10.dp)).background(AresColors.Surface2),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (fraction > 0f) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fraction.coerceIn(0.08f, 1f))
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (fraction >= 1f) AresColors.Volt else AresColors.Volt.copy(alpha = 0.5f)),
                        )
                    }
                }
                Text(
                    date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = AresType.Label,
                    color = if (date == today) AresColors.Volt else AresColors.Muted,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

/** The last 12 weeks, a column per week, a square per day. */
@Composable
private fun Consistency(log: WorkoutLog, plan: WeeklyPlan, today: LocalDate) {
    val firstMonday = Week.mondayOf(today).minusWeeks(11)
    SectionLabel("Last 12 weeks")
    Column(Modifier.fillMaxWidth().card().padding(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (week in 0L until 12L) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (day in 0L until 7L) {
                        val date = firstMonday.plusWeeks(week).plusDays(day)
                        val color = when {
                            date > today -> Color.Transparent
                            else -> when (log.status(date, plan.forDay(date.dayOfWeek))) {
                                DayStatus.Complete -> AresColors.Volt
                                DayStatus.Partial -> AresColors.Volt.copy(alpha = 0.4f)
                                DayStatus.None -> AresColors.Surface2
                            }
                        }
                        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(4.dp)).background(color))
                    }
                }
            }
        }
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendDot(AresColors.Volt, "Complete")
            Spacer(Modifier.width(14.dp))
            LegendDot(AresColors.Volt.copy(alpha = 0.4f), "Started")
            Spacer(Modifier.width(14.dp))
            LegendDot(AresColors.Surface2, "Not logged")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
    Text(label, style = AresType.Small, color = AresColors.Muted, modifier = Modifier.padding(start = 6.dp))
}

@Composable
private fun HistoryCard(day: HistoryDay, plan: WeeklyPlan) {
    val title = plan.forDay(day.date.dayOfWeek).title.ifBlank { "Workout" }
    val sets = day.exercises.sumOf { it.sets }
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).card().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.width(52.dp).clip(RoundedCornerShape(14.dp)).background(AresColors.focusColor(day.date.dayOfWeek).copy(alpha = 0.16f)).padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("${day.date.dayOfMonth}", style = AresType.Number.copy(fontSize = 24.sp), color = AresColors.Text)
                Text(day.date.shortMonth().uppercase(), style = AresType.Label.copy(fontSize = 10.sp), color = AresColors.focusColor(day.date.dayOfWeek))
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(title, style = AresType.Title, color = AresColors.Text)
                Text(
                    "${day.date.dayOfWeek.displayName()} · $sets set${if (sets == 1) "" else "s"}",
                    style = AresType.Small,
                    color = AresColors.Muted,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Column(Modifier.padding(top = 10.dp)) {
            day.exercises.forEach { item ->
                HorizontalDivider(color = AresColors.Line, thickness = 1.dp)
                Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(item.exercise, style = AresType.Body, color = AresColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        describeSets(item.entries)?.let {
                            Text(it, style = AresType.Small, color = AresColors.Muted, modifier = Modifier.padding(top = 1.dp))
                        }
                    }
                    Text(
                        "${item.sets} set${if (item.sets == 1) "" else "s"}",
                        style = AresType.Label.copy(letterSpacing = 0.4.sp),
                        color = AresColors.Volt,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHistory() {
    Column(
        Modifier.fillMaxWidth().card().padding(horizontal = 20.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(AresColors.Volt.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(AresIcons.Dumbbell, contentDescription = null, tint = AresColors.Volt, modifier = Modifier.size(30.dp))
        }
        Text("No workouts logged yet", style = AresType.Title.copy(fontSize = 18.sp), color = AresColors.Text, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
        Text("Complete a set today and it will appear here.", style = AresType.Body, color = AresColors.Muted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun AccountCard(account: Account, hasHistory: Boolean, onDeleteHistory: () -> Unit, onSignOut: () -> Unit) {
    var confirming by remember { mutableStateOf(false) }
    SectionLabel("Account")
    Column(Modifier.fillMaxWidth().card().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(AresColors.Surface2), contentAlignment = Alignment.Center) {
                when (account) {
                    Account.ThisPhone -> Icon(AresIcons.Phone, contentDescription = null, tint = AresColors.Muted, modifier = Modifier.size(20.dp))
                    is Account.Google -> Text(account.label.take(1).uppercase(), style = AresType.Number, color = AresColors.Volt)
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
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (hasHistory) AresButton("Delete history", Modifier.weight(1f)) { confirming = true }
            if (account is Account.Google) AresButton("Sign out", Modifier.weight(1f), onClick = onSignOut)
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
                Text(
                    "Delete",
                    style = AresType.Button,
                    color = AresColors.Error,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                            confirming = false
                            onDeleteHistory()
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            },
            dismissButton = {
                Text(
                    "Cancel",
                    style = AresType.Button,
                    color = AresColors.Text,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = androidx.compose.ui.semantics.Role.Button) { confirming = false }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            },
        )
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = AresType.Body, color = AresColors.Muted, modifier = Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center)
}

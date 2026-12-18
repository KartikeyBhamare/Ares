package com.kartikey.ares.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartikey.ares.UiState
import com.kartikey.ares.data.Exercise
import com.kartikey.ares.data.WorkoutLog
import com.kartikey.ares.data.WorkoutPlan
import com.kartikey.ares.data.completedSets
import com.kartikey.ares.data.isDone
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

@Composable
fun WorkoutScreen(
    state: UiState,
    log: WorkoutLog,
    accent: Color,
    contentPadding: PaddingValues,
    onShowHistory: () -> Unit,
    onChangeWeek: (Int) -> Unit,
    onSelectDay: (DayOfWeek) -> Unit,
    onSwipeDay: (Int) -> Unit,
    onToggleSet: (exercise: String, set: Int) -> Unit,
) {
    val date = state.selectedDate
    val plan = WorkoutPlan.forDay(state.selectedDay)
    val percent = if (plan.totalSets == 0) 0 else Math.round(log.completedSets(date, plan) * 100f / plan.totalSets)

    // Swipe sideways anywhere on the screen to move between days, as in the old app.
    val swipeThreshold = with(LocalDensity.current) { 50.dp.toPx() }
    val swipe by rememberUpdatedState(onSwipeDay)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var dx = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dx = 0f },
                    onDragEnd = { if (abs(dx) > swipeThreshold) swipe(if (dx < 0) 1 else -1) },
                    onHorizontalDrag = { change, amount ->
                        dx += amount
                        change.consume()
                    },
                )
            },
        contentPadding = contentPadding,
    ) {
        item { Header(date, accent, onShowHistory) }
        item { WeekNav(state.weekDates, onChangeWeek) }
        item { WeekStrip(state.weekDates, state.selectedDay, accent, onSelectDay) }
        item { Summary(state.selectedDay, plan.title, percent, accent) }
        items(plan.exercises, key = { it.name }) { exercise ->
            ExerciseCard(
                exercise = exercise,
                isDone = { set -> log.isDone(date, exercise.name, set) },
                locked = !state.selectedIsToday,
                accent = accent,
                onToggle = { set -> onToggleSet(exercise.name, set) },
            )
        }
    }
}

@Composable
private fun Header(date: LocalDate, accent: Color, onShowHistory: () -> Unit) {
    Row(Modifier.padding(bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Tile(Modifier.semantics { contentDescription = "Ares" }) { DumbbellIcon(accent) }
        Column(Modifier.padding(start = 11.dp)) {
            Text("Ares", color = AresColors.Text, fontSize = 25.sp, fontWeight = FontWeight.Bold, lineHeight = 25.sp)
            Text(
                "${date.dayOfWeek.displayName()} ${date.dayOfMonth} ${date.shortMonth()}",
                color = AresColors.Muted,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Tile(
            Modifier
                .clip(RoundedCornerShape(13.dp))
                .clickable(onClickLabel = "Workout history", role = Role.Button, onClick = onShowHistory),
        ) { CalendarIcon(accent) }
    }
}

@Composable
private fun WeekNav(dates: List<LocalDate>, onChangeWeek: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        ArrowButton("‹", "Previous week") { onChangeWeek(-1) }
        Text(
            "${dates.first().dayOfMonth} ${dates.first().shortMonth()} – ${dates.last().dayOfMonth} ${dates.last().shortMonth()}",
            color = AresColors.Muted,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        ArrowButton("›", "Next week") { onChangeWeek(1) }
    }
}

@Composable
private fun ArrowButton(symbol: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(43.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(AresColors.Surface)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Text(symbol, color = AresColors.Muted, fontSize = 24.sp) }
}

@Composable
private fun WeekStrip(dates: List<LocalDate>, selected: DayOfWeek, accent: Color, onSelectDay: (DayOfWeek) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 19.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        dates.forEach { date ->
            val isSelected = date.dayOfWeek == selected
            Column(
                Modifier
                    .weight(1f)
                    .height(68.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(if (isSelected) accent else AresColors.Surface)
                    .clickable(role = Role.Tab) { onSelectDay(date.dayOfWeek) },
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(),
                    color = if (isSelected) AresColors.OnAccent else AresColors.Muted,
                    fontSize = 10.sp,
                )
                Text(
                    "${date.dayOfMonth}",
                    color = if (isSelected) AresColors.OnAccent else AresColors.Text,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
private fun Summary(day: DayOfWeek, title: String, percent: Int, accent: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(AresColors.Surface)
            .padding(horizontal = 19.dp, vertical = 21.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                day.displayName().uppercase(),
                color = AresColors.Muted,
                fontSize = 12.sp,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            Text(
                title,
                color = AresColors.Text,
                fontSize = 25.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp,
            )
        }
        ProgressRing(percent, accent)
    }
}

@Composable
private fun ExerciseCard(
    exercise: Exercise,
    isDone: (Int) -> Boolean,
    locked: Boolean,
    accent: Color,
    onToggle: (Int) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(AresColors.Surface)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                exercise.name,
                color = AresColors.Text,
                fontSize = 18.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.4).sp,
            )
            Text(exercise.prescription, color = AresColors.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (set in 1..exercise.sets) {
                SetButton(set, exercise.name, isDone(set), locked, accent) { onToggle(set) }
            }
        }
    }
}

@Composable
private fun SetButton(set: Int, exercise: String, done: Boolean, locked: Boolean, accent: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        Modifier
            .size(38.dp)
            .alpha(if (locked) 0.35f else 1f)
            .clip(shape)
            .background(if (done) accent else AresColors.Surface2)
            .border(1.dp, if (done) accent else AresColors.Line, shape)
            .clickable(enabled = !locked, role = Role.Checkbox, onClick = onClick)
            .semantics { contentDescription = "$exercise set $set, ${if (done) "done" else "not done"}" },
        contentAlignment = Alignment.Center,
    ) {
        if (done) Text("✓", color = AresColors.OnAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

internal fun DayOfWeek.displayName(): String = getDisplayName(TextStyle.FULL, Locale.getDefault())

internal fun LocalDate.shortMonth(): String = month.getDisplayName(TextStyle.SHORT, Locale.getDefault())


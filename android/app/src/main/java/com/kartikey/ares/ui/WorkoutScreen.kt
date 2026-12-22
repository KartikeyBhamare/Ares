package com.kartikey.ares.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartikey.ares.ActiveTimer
import com.kartikey.ares.UiState
import com.kartikey.ares.WorkoutActions
import com.kartikey.ares.data.DayStatus
import com.kartikey.ares.data.Exercise
import com.kartikey.ares.data.SetEntry
import com.kartikey.ares.data.Target
import com.kartikey.ares.data.WorkoutLog
import com.kartikey.ares.data.WorkoutPlan
import com.kartikey.ares.data.completedSets
import com.kartikey.ares.data.describeSets
import com.kartikey.ares.data.status
import com.kartikey.ares.data.streak
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

/** One pager page per date, counted from [FIRST_DAY], so you can swipe across weeks. */
internal object DayPages {
    private val FIRST_DAY: LocalDate = LocalDate.of(2020, 1, 6)
    const val COUNT = 40_000

    fun dateOf(page: Int): LocalDate = FIRST_DAY.plusDays(page.toLong())

    fun pageOf(date: LocalDate): Int = ChronoUnit.DAYS.between(FIRST_DAY, date).toInt().coerceIn(0, COUNT - 1)
}

/** Which set the details sheet is open for. */
private data class SetRef(val date: LocalDate, val exercise: Exercise, val set: Int)

/**
 * @param insets the system bar insets; the screen adds its own margins.
 */
@Composable
fun WorkoutScreen(state: UiState, log: WorkoutLog, insets: PaddingValues, actions: WorkoutActions) {
    val accent by animateColorAsState(AresColors.accentFor(state.selectedDate.dayOfWeek), label = "accent")
    val pager = rememberPagerState(initialPage = DayPages.pageOf(state.selectedDate)) { DayPages.COUNT }
    val currentActions by rememberUpdatedState(actions)
    var sheetFor by remember { mutableStateOf<SetRef?>(null) }

    // Tapping a day, the week arrows or Today moves the pager...
    LaunchedEffect(state.selectedDate) {
        val page = DayPages.pageOf(state.selectedDate)
        when {
            pager.currentPage == page -> Unit
            abs(pager.currentPage - page) > 7 -> pager.scrollToPage(page)
            else -> pager.animateScrollToPage(page)
        }
    }
    // ...and swiping the pager selects the day it lands on.
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { currentActions.selectDate(DayPages.dateOf(it)) }
    }

    // Keep the screen on while a countdown runs, so it stays visible mid-exercise.
    val view = LocalView.current
    val timing = state.timer != null
    DisposableEffect(timing) {
        view.keepScreenOn = timing
        onDispose { view.keepScreenOn = false }
    }

    val direction = LocalLayoutDirection.current
    val start = insets.calculateStartPadding(direction) + 13.dp
    val end = insets.calculateEndPadding(direction) + 13.dp
    val bottomInset = insets.calculateBottomPadding()

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(start = start, end = end, top = insets.calculateTopPadding() + 20.dp)) {
                Header(state.selectedDate, accent, actions::showHistory)
                WeekNav(state.weekDates, showToday = state.selectedDate != state.today, accent, actions)
                WeekStrip(state.weekDates, state.selectedDate, state.today, log, accent, actions::selectDate)
            }
            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f),
                beyondViewportPageCount = 1,
                key = { it },
            ) { page ->
                val date = DayPages.dateOf(page)
                DayPage(
                    date = date,
                    state = state,
                    log = log,
                    padding = PaddingValues(start = start, end = end, bottom = bottomInset + if (timing) 130.dp else 35.dp),
                    actions = actions,
                    onLongPress = { exercise, set -> sheetFor = SetRef(date, exercise, set) },
                )
            }
        }
        TimerDock(
            timer = state.timer,
            accent = accent,
            actions = actions,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = start, end = end, bottom = bottomInset + 12.dp),
        )
        CelebrationOverlay(state.celebration, accent, actions::dismissCelebration)
    }

    sheetFor?.let { ref ->
        SetSheet(
            date = ref.date,
            exercise = ref.exercise,
            set = ref.set,
            log = log,
            accent = AresColors.accentFor(ref.date.dayOfWeek),
            actions = actions,
            onDismiss = { sheetFor = null },
        )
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
private fun WeekNav(dates: List<LocalDate>, showToday: Boolean, accent: Color, actions: WorkoutActions) {
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        ArrowButton("‹", "Previous week") { actions.changeWeek(-1) }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${dates.first().dayOfMonth} ${dates.first().shortMonth()} – ${dates.last().dayOfMonth} ${dates.last().shortMonth()}",
                color = AresColors.Muted,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
            )
            AnimatedVisibility(showToday, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                Text(
                    "Today",
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .clickable(role = Role.Button, onClick = actions::goToToday)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
        ArrowButton("›", "Next week") { actions.changeWeek(1) }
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
private fun WeekStrip(
    dates: List<LocalDate>,
    selected: LocalDate,
    today: LocalDate,
    log: WorkoutLog,
    accent: Color,
    onSelect: (LocalDate) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        dates.forEach { date ->
            val isSelected = date == selected
            val shape = RoundedCornerShape(15.dp)
            val background by animateColorAsState(if (isSelected) accent else AresColors.Surface, label = "tile")
            val status = log.status(date)
            Column(
                Modifier
                    .weight(1f)
                    .height(68.dp)
                    .clip(shape)
                    .background(background)
                    .then(
                        // A thin outline marks today when another day is selected.
                        if (date == today && !isSelected) Modifier.border(1.5.dp, AresColors.accentFor(today.dayOfWeek).copy(alpha = 0.7f), shape) else Modifier,
                    )
                    .clickable(role = Role.Tab) { onSelect(date) }
                    .semantics {
                        contentDescription = "${date.dayOfWeek.displayName()} ${date.dayOfMonth}" +
                            when (status) {
                                DayStatus.Complete -> ", complete"
                                DayStatus.Partial -> ", started"
                                DayStatus.None -> ""
                            }
                    },
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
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
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                StatusDot(status, if (isSelected) AresColors.OnAccent else AresColors.accentFor(date.dayOfWeek))
            }
        }
    }
}

/** Filled when the day's plan is done, a ring when it's started, blank otherwise. */
@Composable
private fun StatusDot(status: DayStatus, color: Color) {
    val modifier = Modifier.size(6.dp).clip(CircleShape)
    when (status) {
        DayStatus.Complete -> Box(modifier.background(color))
        DayStatus.Partial -> Box(modifier.border(1.5.dp, color, CircleShape))
        DayStatus.None -> Box(modifier)
    }
}

@Composable
private fun DayPage(
    date: LocalDate,
    state: UiState,
    log: WorkoutLog,
    padding: PaddingValues,
    actions: WorkoutActions,
    onLongPress: (Exercise, Int) -> Unit,
) {
    val plan = WorkoutPlan.forDay(date.dayOfWeek)
    val accent = AresColors.accentFor(date.dayOfWeek)
    val percent = if (plan.totalSets == 0) 0 else Math.round(log.completedSets(date, plan) * 100f / plan.totalSets)
    val canLog = state.canLog(date)
    val work = state.timer as? ActiveTimer.Work

    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item {
            Summary(date.dayOfWeek, plan.title, percent, accent, streak = if (date == state.today) log.streak(date) else 0)
        }
        item { DayNotice(date, state, accent, actions) }
        items(plan.exercises, key = { it.name }) { exercise ->
            ExerciseCard(
                exercise = exercise,
                sets = log[date.toString()]?.get(exercise.name).orEmpty(),
                enabled = canLog,
                runningSet = work?.takeIf { it.date == date && it.exercise == exercise.name },
                accent = accent,
                onTap = { set -> actions.tapSet(date, exercise, set) },
                onLongPress = { set -> onLongPress(exercise, set) },
            )
        }
    }
}

@Composable
private fun Summary(day: DayOfWeek, title: String, percent: Int, accent: Color, streak: Int) {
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
            Text(day.displayName().uppercase(), color = AresColors.Muted, fontSize = 12.sp, letterSpacing = 1.sp, modifier = Modifier.padding(bottom = 6.dp))
            Text(title, color = AresColors.Text, fontSize = 25.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp)
            if (streak > 0) StreakPill(streak, accent, Modifier.padding(top = 10.dp))
        }
        ProgressRing(percent, accent)
    }
}

@Composable
fun StreakPill(streak: Int, accent: Color, modifier: Modifier = Modifier) {
    Text(
        "🔥 $streak-day streak",
        color = accent,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .clip(RoundedCornerShape(99.dp))
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Explains why a day can't be logged, and lets you unlock a past day you forgot to log. */
@Composable
private fun DayNotice(date: LocalDate, state: UiState, accent: Color, actions: WorkoutActions) {
    val (text, button) = when {
        date > state.today -> "Upcoming. You can log this day when it comes." to null
        date == state.editingDate -> "Filling in ${date.dayOfWeek.displayName()} ${date.dayOfMonth} ${date.shortMonth()}" to ("Done" to actions::stopEditing)
        date < state.today -> "Past day. Forgot to log something?" to ("Edit" to { actions.editDay(date) })
        else -> return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(AresColors.Surface)
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
            .height(36.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = AresColors.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        button?.let { (label, onClick) ->
            Text(
                label,
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun ExerciseCard(
    exercise: Exercise,
    sets: Map<Int, SetEntry>,
    enabled: Boolean,
    runningSet: ActiveTimer.Work?,
    accent: Color,
    onTap: (Int) -> Unit,
    onLongPress: (Int) -> Unit,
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
            Text(exercise.name, color = AresColors.Text, fontSize = 18.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp)
            Text(exercise.prescription, color = AresColors.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (set in 1..exercise.sets) {
                SetButton(
                    exercise = exercise,
                    set = set,
                    entry = sets[set],
                    enabled = enabled,
                    running = runningSet?.takeIf { it.set == set },
                    accent = accent,
                    onTap = { onTap(set) },
                    onLongPress = if (exercise.hasDetails) ({ onLongPress(set) }) else null,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SetButton(
    exercise: Exercise,
    set: Int,
    entry: SetEntry?,
    enabled: Boolean,
    running: ActiveTimer.Work?,
    accent: Color,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)?,
) {
    val done = entry != null
    val shape = RoundedCornerShape(11.dp)
    val background by animateColorAsState(if (done) accent else AresColors.Surface2, label = "set")

    // A quick "pop" when a set is ticked (not when the screen first shows it ticked).
    val scale = remember { Animatable(1f) }
    var wasDone by remember { mutableStateOf(done) }
    LaunchedEffect(done) {
        if (done && !wasDone) {
            scale.snapTo(0.8f)
            scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
        }
        wasDone = done
    }

    Box(
        Modifier
            .size(38.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .alpha(if (enabled) 1f else 0.35f)
            .clip(shape)
            .background(background)
            .border(if (running != null) 2.dp else 1.dp, if (done || running != null) accent else AresColors.Line, shape)
            .combinedClickable(
                enabled = enabled,
                role = Role.Checkbox,
                onClick = onTap,
                onLongClick = onLongPress,
                onLongClickLabel = if (onLongPress != null) "Edit reps and band" else null,
            )
            .semantics { contentDescription = setDescription(exercise, set, entry, running != null) },
        contentAlignment = Alignment.Center,
    ) {
        when {
            running != null -> {
                val left = ceil((running.endsAt - rememberElapsedRealtime()).coerceAtLeast(0) / 1000.0).toInt()
                Text("$left", color = accent, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            }
            else -> AnimatedVisibility(done, enter = scaleIn() + fadeIn(), exit = fadeOut()) {
                val label = entry?.let { setLabel(exercise, it) }
                if (label == null) {
                    CheckMark(AresColors.OnAccent, Modifier.size(22.dp), strokeWidth = 2.5.dp)
                } else {
                    Text(label, color = AresColors.OnAccent, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        entry?.band?.let { band ->
            BandSwatch(band, Modifier.align(Alignment.TopEnd).padding(3.dp).size(8.dp))
        }
    }
}

/** A number on the set button when it differs from the plan (e.g. 10 of 12 reps); null shows a tick. */
private fun setLabel(exercise: Exercise, entry: SetEntry): String? = when (val target = exercise.target) {
    is Target.Reps -> entry.reps?.takeIf { it != target.count }?.toString()
    is Target.Seconds -> entry.seconds?.takeIf { it != target.count }?.toString()
    is Target.Steps -> null
}

private fun setDescription(exercise: Exercise, set: Int, entry: SetEntry?, running: Boolean): String {
    val state = when {
        running -> "timing"
        entry == null -> "not done"
        else -> listOfNotNull("done", describeSets(listOf(entry))).joinToString(", ")
    }
    return "${exercise.name} set $set, $state"
}

internal fun DayOfWeek.displayName(): String = getDisplayName(TextStyle.FULL, Locale.getDefault())

internal fun LocalDate.shortMonth(): String = month.getDisplayName(TextStyle.SHORT, Locale.getDefault())

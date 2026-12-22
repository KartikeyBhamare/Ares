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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartikey.ares.ActiveTimer
import com.kartikey.ares.UiState
import com.kartikey.ares.WorkoutActions
import com.kartikey.ares.data.DayPlan
import com.kartikey.ares.data.DayStatus
import com.kartikey.ares.data.Exercise
import com.kartikey.ares.data.SetEntry
import com.kartikey.ares.data.Target
import com.kartikey.ares.data.WeeklyPlan
import com.kartikey.ares.data.WorkoutLog
import com.kartikey.ares.data.completedSets
import com.kartikey.ares.data.describeSets
import com.kartikey.ares.data.previousSession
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

/** A change to the weekly plan being made in a sheet. */
private sealed interface PlanEdit {
    /** Adding an exercise to [day] ([index] null), or editing the one at [index]. */
    data class ExerciseAt(val day: DayOfWeek, val index: Int?) : PlanEdit

    data class Name(val day: DayOfWeek) : PlanEdit
}

/**
 * @param insets the system bar insets plus the bottom navigation bar; the screen adds its own margins.
 */
@Composable
fun WorkoutScreen(state: UiState, log: WorkoutLog, plan: WeeklyPlan, insets: PaddingValues, actions: WorkoutActions) {
    val pager = rememberPagerState(initialPage = DayPages.pageOf(state.selectedDate)) { DayPages.COUNT }
    val currentActions by rememberUpdatedState(actions)
    var sheetFor by remember { mutableStateOf<SetRef?>(null) }
    var planEdit by remember { mutableStateOf<PlanEdit?>(null) }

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
    val start = insets.calculateStartPadding(direction) + 16.dp
    val end = insets.calculateEndPadding(direction) + 16.dp
    val bottomInset = insets.calculateBottomPadding()

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(start = start, end = end, top = insets.calculateTopPadding() + 14.dp)) {
                TopBar(streak = log.streak(state.today))
                WeekHeader(state.weekDates, showToday = state.selectedDate != state.today, actions)
                WeekStrip(state.weekDates, state.selectedDate, state.today, log, plan, actions::selectDate)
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
                    plan = plan.forDay(date.dayOfWeek),
                    weekIsEmpty = plan.isEmpty,
                    state = state,
                    log = log,
                    padding = PaddingValues(start = start, end = end, top = 6.dp, bottom = bottomInset + if (timing) 128.dp else 24.dp),
                    actions = actions,
                    onLongPress = { exercise, set -> sheetFor = SetRef(date, exercise, set) },
                    onEditExercise = { index -> planEdit = PlanEdit.ExerciseAt(date.dayOfWeek, index) },
                    onRenameDay = { planEdit = PlanEdit.Name(date.dayOfWeek) },
                )
            }
        }
        TimerDock(
            timer = state.timer,
            actions = actions,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = start, end = end, bottom = bottomInset + 10.dp),
        )
    }

    sheetFor?.let { ref ->
        SetSheet(
            date = ref.date,
            exercise = ref.exercise,
            set = ref.set,
            log = log,
            actions = actions,
            onDismiss = { sheetFor = null },
        )
    }

    when (val edit = planEdit) {
        is PlanEdit.ExerciseAt -> AresSheet(onDismiss = { planEdit = null }) { close ->
            val exercises = plan.forDay(edit.day).exercises
            val existing = edit.index?.let { exercises.getOrNull(it) }
            ExerciseEditor(
                day = edit.day,
                existing = existing,
                takenNames = exercises.map { it.name }.toSet() - setOfNotNull(existing?.name),
                onSave = { exercise ->
                    actions.saveExercise(edit.day, edit.index, exercise)
                    close()
                },
                onDelete = edit.index?.takeIf { existing != null }?.let { index ->
                    {
                        actions.deleteExercise(edit.day, index)
                        close()
                    }
                },
                onCancel = close,
            )
        }
        is PlanEdit.Name -> AresSheet(onDismiss = { planEdit = null }) { close ->
            DayNameEditor(
                day = edit.day,
                current = plan.forDay(edit.day).title,
                onSave = { title ->
                    actions.renameDay(edit.day, title)
                    close()
                },
                onCancel = close,
            )
        }
        null -> Unit
    }
}

@Composable
private fun TopBar(streak: Int) {
    Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(AresIcons.Mark, contentDescription = null, tint = AresColors.Volt, modifier = Modifier.size(34.dp).offset(x = (-4).dp))
        Text(
            "ARES",
            style = AresType.Headline.copy(fontSize = 26.sp, letterSpacing = 3.sp),
            color = AresColors.Text,
            modifier = Modifier.semantics { contentDescription = "Ares" },
        )
        Spacer(Modifier.weight(1f))
        if (streak > 0) StreakChip(streak)
    }
}

@Composable
private fun WeekHeader(dates: List<LocalDate>, showToday: Boolean, actions: WorkoutActions) {
    val tap = rememberHaptic()
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${dates.first().dayOfMonth} ${dates.first().shortMonth()} – ${dates.last().dayOfMonth} ${dates.last().shortMonth()}".uppercase(),
            style = AresType.Label,
            color = AresColors.Muted,
            modifier = Modifier.weight(1f).padding(start = 2.dp),
        )
        AnimatedVisibility(showToday, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            Text(
                "Today",
                style = AresType.Small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                color = AresColors.OnVolt,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(AresColors.Volt)
                    .clickable(role = Role.Button) {
                        tap()
                        actions.goToToday()
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        RoundIconButton(AresIcons.ChevronLeft, "Previous week") {
            tap()
            actions.changeWeek(-1)
        }
        Spacer(Modifier.width(6.dp))
        RoundIconButton(AresIcons.ChevronRight, "Next week") {
            tap()
            actions.changeWeek(1)
        }
    }
}

@Composable
private fun RoundIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(AresColors.Surface)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = AresColors.Muted, modifier = Modifier.size(18.dp)) }
}

@Composable
private fun WeekStrip(
    dates: List<LocalDate>,
    selected: LocalDate,
    today: LocalDate,
    log: WorkoutLog,
    plan: WeeklyPlan,
    onSelect: (LocalDate) -> Unit,
) {
    val tap = rememberHaptic()
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        dates.forEach { date ->
            val isSelected = date == selected
            val status = log.status(date, plan.forDay(date.dayOfWeek))
            val circle by animateColorAsState(if (isSelected) AresColors.Volt else Color.Transparent, label = "day")
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(role = Role.Tab) {
                        if (!isSelected) tap()
                        onSelect(date)
                    }
                    .padding(vertical = 4.dp)
                    .semantics {
                        contentDescription = "${date.dayOfWeek.displayName()} ${date.dayOfMonth}" +
                            when (status) {
                                DayStatus.Complete -> ", complete"
                                DayStatus.Partial -> ", started"
                                DayStatus.None -> ""
                            }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(),
                    style = AresType.Label.copy(fontSize = 10.sp, letterSpacing = 0.8.sp),
                    color = if (date == today) AresColors.Volt else AresColors.Faint,
                )
                Box(
                    Modifier
                        .padding(top = 6.dp, bottom = 5.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(circle)
                        .then(if (date == today && !isSelected) Modifier.border(1.5.dp, AresColors.Volt, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "${date.dayOfMonth}",
                        style = AresType.Number.copy(fontSize = 18.sp),
                        color = if (isSelected) AresColors.OnVolt else AresColors.Text,
                    )
                }
                StatusDot(status)
            }
        }
    }
}

/** Filled when the day's plan is done, a ring when it's started, blank otherwise. */
@Composable
private fun StatusDot(status: DayStatus) {
    val modifier = Modifier.size(6.dp).clip(CircleShape)
    when (status) {
        DayStatus.Complete -> Box(modifier.background(AresColors.Volt))
        DayStatus.Partial -> Box(modifier.border(1.5.dp, AresColors.Volt, CircleShape))
        DayStatus.None -> Box(modifier)
    }
}

@Composable
private fun DayPage(
    date: LocalDate,
    plan: DayPlan,
    /** Nothing planned on any day yet: offer to write the whole week at once. */
    weekIsEmpty: Boolean,
    state: UiState,
    log: WorkoutLog,
    padding: PaddingValues,
    actions: WorkoutActions,
    onLongPress: (Exercise, Int) -> Unit,
    onEditExercise: (index: Int?) -> Unit,
    onRenameDay: () -> Unit,
) {
    val canLog = state.canLog(date)
    val work = state.timer as? ActiveTimer.Work
    val day = log[date.toString()].orEmpty()
    val exercisesDone = plan.exercises.count { (day[it.name]?.size ?: 0) >= it.sets }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item { Hero(date, state.today, plan, log.completedSets(date, plan), onRenameDay) }
        if (plan.isRest) {
            item {
                EmptyDay(
                    date.dayOfWeek,
                    onAdd = { onEditExercise(null) },
                    onWriteWeek = if (weekIsEmpty) actions::openPlanBuilder else null,
                )
            }
            return@LazyColumn
        }
        item { DayNotice(date, state, actions) }
        item { SectionLabel("Exercises", trailing = "$exercisesDone/${plan.exercises.size} done") }
        itemsIndexed(plan.exercises, key = { _, exercise -> exercise.name }) { index, exercise ->
            ExerciseCard(
                number = index + 1,
                exercise = exercise,
                day = date.dayOfWeek,
                sets = day[exercise.name].orEmpty(),
                lastTime = log.previousSession(exercise.name, date)?.let { (_, sets) -> describeSets(sets.values) },
                enabled = canLog,
                runningSet = work?.takeIf { it.date == date && it.exercise == exercise.name },
                onTap = { set -> actions.tapSet(date, exercise, set) },
                onLongPress = { set -> onLongPress(exercise, set) },
                onEdit = { onEditExercise(index) },
            )
        }
        item { AddExerciseButton { onEditExercise(null) } }
    }
}

/** A day with nothing planned: say so, and offer to build it. */
@Composable
private fun EmptyDay(day: DayOfWeek, onAdd: () -> Unit, onWriteWeek: (() -> Unit)?) {
    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp).card().padding(horizontal = 20.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(AresColors.Volt.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(AresIcons.Dumbbell, contentDescription = null, tint = AresColors.Volt, modifier = Modifier.size(30.dp))
        }
        Text(
            "Nothing planned for ${day.displayName()}",
            style = AresType.Title.copy(fontSize = 18.sp),
            color = AresColors.Text,
            modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
        )
        Text(
            "Add the exercises you do on ${day.displayName()}s. They repeat every week. Leave it empty for a rest day.",
            style = AresType.Body,
            color = AresColors.Muted,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        AresButton("Add exercise", Modifier.padding(top = 18.dp).fillMaxWidth(), primary = true, onClick = onAdd)
        if (onWriteWeek != null) {
            AresButton("Write your whole week with Claude", Modifier.padding(top = 8.dp).fillMaxWidth(), onClick = onWriteWeek)
        }
    }
}

@Composable
private fun AddExerciseButton(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 5.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(1.5.dp, AresColors.Line, RoundedCornerShape(22.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AresIcons.Plus, contentDescription = null, tint = AresColors.Volt, modifier = Modifier.size(20.dp))
        Text("Add exercise", style = AresType.Button, color = AresColors.Volt, modifier = Modifier.padding(start = 8.dp))
    }
}

/** The day's banner: what you're training, how big the session is, and how far along you are. */
@Composable
internal fun Hero(date: LocalDate, today: LocalDate, plan: DayPlan, setsDone: Int, onRename: () -> Unit) {
    val focus = AresColors.focusColor(date.dayOfWeek)
    val fraction = if (plan.totalSets == 0) 0f else setsDone.toFloat() / plan.totalSets
    val percent = Math.round(fraction * 100)
    val dayLabel = when (date) {
        today -> "Today · ${date.dayOfWeek.displayName()}"
        today.minusDays(1) -> "Yesterday · ${date.dayOfWeek.displayName()}"
        today.plusDays(1) -> "Tomorrow · ${date.dayOfWeek.displayName()}"
        else -> "${date.dayOfWeek.displayName()} ${date.dayOfMonth} ${date.shortMonth()}"
    }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(focus, lerp(focus, AresColors.Background, 0.62f)))),
    ) {
        Icon(
            AresIcons.Dumbbell,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.09f),
            modifier = Modifier.align(Alignment.BottomEnd).offset(x = 44.dp, y = 40.dp).size(200.dp).rotate(-28f),
        )
        Column(Modifier.padding(start = 20.dp, end = 18.dp, top = 18.dp, bottom = 20.dp)) {
            Text(dayLabel.uppercase(), style = AresType.Label, color = Color.White.copy(alpha = 0.78f))
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClickLabel = "Name ${date.dayOfWeek.displayName()}", role = Role.Button, onClick = onRename),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(plan.displayTitle.uppercase(), style = AresType.Hero, color = Color.White, modifier = Modifier.weight(1f, fill = false))
                    Icon(
                        AresIcons.Pencil,
                        contentDescription = "Name ${date.dayOfWeek.displayName()}",
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.padding(start = 8.dp, bottom = 8.dp).size(18.dp),
                    )
                }
                if (!plan.isRest) {
                    Ring(fraction, Color.White, Color.White.copy(alpha = 0.22f), size = 74.dp, width = 7.dp) {
                        if (percent >= 100) {
                            CheckMark(Color.White, Modifier.size(44.dp), strokeWidth = 4.dp)
                        } else {
                            Text("$percent%", style = AresType.Number.copy(fontSize = 21.sp), color = Color.White)
                        }
                    }
                }
            }
            if (plan.isRest) {
                Text("No exercises planned", style = AresType.Body, color = Color.White.copy(alpha = 0.75f), modifier = Modifier.padding(top = 10.dp))
            } else {
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                    HeroStat("${plan.exercises.size}", "Exercises")
                    HeroStat("$setsDone/${plan.totalSets}", "Sets")
                    plan.estimatedMinutes?.let { HeroStat("~$it", "Min") }
                }
            }
        }
    }
}

@Composable
private fun HeroStat(value: String, label: String) {
    Column {
        Text(value, style = AresType.Number.copy(fontSize = 24.sp), color = Color.White)
        Text(label.uppercase(), style = AresType.Label.copy(fontSize = 10.sp), color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(top = 2.dp))
    }
}

/** Explains why a day can't be logged, and lets you unlock a past day you forgot to log. */
@Composable
private fun DayNotice(date: LocalDate, state: UiState, actions: WorkoutActions) {
    val (text, button) = when {
        date > state.today -> "Upcoming. You can log this day when it comes." to null
        date == state.editingDate -> "Filling in ${date.dayOfWeek.displayName()} ${date.dayOfMonth} ${date.shortMonth()}" to ("Done" to actions::stopEditing)
        date < state.today -> "Past day. Forgot to log something?" to ("Edit" to { actions.editDay(date) })
        else -> return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .card(radius = 18.dp)
            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
            .height(36.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AresIcons.Clock, contentDescription = null, tint = AresColors.Muted, modifier = Modifier.size(18.dp))
        Text(text, style = AresType.Small, color = AresColors.Muted, modifier = Modifier.weight(1f).padding(start = 10.dp))
        button?.let { (label, onClick) ->
            Text(
                label,
                style = AresType.Small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                color = AresColors.OnVolt,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(AresColors.Volt)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun ExerciseCard(
    number: Int,
    exercise: Exercise,
    day: java.time.DayOfWeek,
    sets: Map<Int, SetEntry>,
    lastTime: String?,
    enabled: Boolean,
    runningSet: ActiveTimer.Work?,
    onTap: (Int) -> Unit,
    onLongPress: (Int) -> Unit,
    onEdit: () -> Unit,
) {
    val complete = sets.size >= exercise.sets
    // Finished work takes the day's colour; neon yellow is kept for what's still to do.
    val focus = AresColors.focusColor(day)
    val border by animateColorAsState(if (complete) focus.copy(alpha = 0.5f) else Color.Transparent, label = "card")
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .card()
            .border(1.5.dp, border, RoundedCornerShape(22.dp))
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NumberBadge(number, complete, focus)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(exercise.name, style = AresType.Title, color = AresColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(exercise.goal(), style = AresType.Small, color = AresColors.Muted, modifier = Modifier.padding(top = 2.dp))
            }
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClickLabel = "Edit ${exercise.name}", role = Role.Button, onClick = onEdit)
                    .semantics { contentDescription = "Edit ${exercise.name}" },
                contentAlignment = Alignment.Center,
            ) { Icon(AresIcons.Pencil, contentDescription = null, tint = AresColors.Faint, modifier = Modifier.size(18.dp)) }
        }
        if (lastTime != null) {
            Text(
                "Last time: $lastTime",
                style = AresType.Small,
                color = AresColors.Faint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 10.dp, start = 2.dp),
            )
        }
        // Up to five sets a row, so the buttons stay big enough to tap.
        (1..exercise.sets).chunked(SETS_PER_ROW).forEach { row ->
            Row(Modifier.padding(top = if (row.first() == 1) 12.dp else 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (set in row) {
                    SetChip(
                        exercise = exercise,
                        day = day,
                        set = set,
                        entry = sets[set],
                        enabled = enabled,
                        running = runningSet?.takeIf { it.set == set },
                        onTap = { onTap(set) },
                        onLongPress = { onLongPress(set) },
                        modifier = Modifier.weight(1f),
                    )
                }
                // Keep the last row's buttons the same width as the others.
                if (exercise.sets > SETS_PER_ROW) repeat(SETS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** "01" in a tile; a tick once every set is done. */
@Composable
private fun NumberBadge(number: Int, complete: Boolean, focus: Color) {
    val background by animateColorAsState(if (complete) focus else AresColors.Surface2, label = "badge")
    Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(background), contentAlignment = Alignment.Center) {
        if (complete) {
            Icon(AresIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        } else {
            Text("%02d".format(number), style = AresType.Number.copy(fontSize = 19.sp), color = AresColors.Muted)
        }
    }
}

private const val SETS_PER_ROW = 5

/** "3 × 12 reps", "3 × 30 s". */
internal fun Exercise.goal(): String = when (val t = target) {
    is Target.Reps -> "$sets × ${t.count} reps"
    is Target.Seconds -> "$sets × ${t.count} s"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SetChip(
    exercise: Exercise,
    day: java.time.DayOfWeek,
    set: Int,
    entry: SetEntry?,
    enabled: Boolean,
    running: ActiveTimer.Work?,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier,
) {
    val done = entry != null
    val shape = RoundedCornerShape(15.dp)
    val longPressTap = rememberHaptic(HapticFeedbackType.LongPress)
    val tint = AresColors.focusTint(day)
    val background by animateColorAsState(
        when {
            done -> AresColors.focusColor(day).copy(alpha = 0.24f)
            running != null -> AresColors.Volt.copy(alpha = 0.12f)
            else -> AresColors.Surface2
        },
        label = "set",
    )

    // A quick "pop" when a set is ticked (not when the screen first shows it ticked).
    val scale = remember { Animatable(1f) }
    var wasDone by remember { mutableStateOf(done) }
    LaunchedEffect(done) {
        if (done && !wasDone) {
            scale.snapTo(0.85f)
            scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
        }
        wasDone = done
    }

    Box(
        modifier
            .height(58.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .background(background)
            .border(
                when {
                    running != null -> 2.dp
                    done -> 1.5.dp
                    else -> 0.dp
                },
                when {
                    running != null -> AresColors.Volt
                    done -> tint.copy(alpha = 0.45f)
                    else -> Color.Transparent
                },
                shape,
            )
            .combinedClickable(
                enabled = enabled,
                role = Role.Checkbox,
                onClick = onTap,
                onLongClick = {
                    longPressTap()
                    onLongPress()
                },
                onLongClickLabel = "Edit reps and band",
            )
            .semantics { contentDescription = setDescription(exercise, set, entry, running != null) },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (running != null) "HOLD" else "SET $set",
                style = AresType.Label.copy(fontSize = 9.5.sp),
                color = if (done) tint else AresColors.Faint,
            )
            if (running != null) {
                val left = ceil((running.endsAt - rememberElapsedRealtime()).coerceAtLeast(0) / 1000.0).toInt()
                Text("${left}s", style = AresType.Number.copy(fontSize = 21.sp), color = AresColors.Volt)
            } else {
                Text(setValue(exercise, entry), style = AresType.Number.copy(fontSize = 21.sp), color = if (done) AresColors.Text else AresColors.Muted)
            }
        }
    }
}

/** What the set button shows: the reps or seconds logged, otherwise the plan's. */
private fun setValue(exercise: Exercise, entry: SetEntry?): String = when (val target = exercise.target) {
    is Target.Reps -> "${entry?.reps ?: target.count}"
    is Target.Seconds -> "${entry?.seconds ?: target.count}s"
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

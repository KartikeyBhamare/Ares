package com.kartikey.ares.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartikey.ares.WorkoutActions
import com.kartikey.ares.data.Band
import com.kartikey.ares.data.Exercise
import com.kartikey.ares.data.SetEntry
import com.kartikey.ares.data.WorkoutLog
import com.kartikey.ares.data.describeSets
import com.kartikey.ares.data.entry
import com.kartikey.ares.data.previousSession
import com.kartikey.ares.data.suggestedEntry
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The bottom sheet a long-press on a set opens, for recording reps (or seconds) and band. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetSheet(
    date: LocalDate,
    exercise: Exercise,
    set: Int,
    log: WorkoutLog,
    actions: WorkoutActions,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }
    val existing = log.entry(date, exercise.name, set)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AresColors.Surface,
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 14.dp).size(36.dp, 4.dp).clip(RoundedCornerShape(99.dp)).background(AresColors.Line))
        },
    ) {
        SetDetails(
            exercise = exercise,
            set = set,
            existing = existing,
            suggested = existing ?: log.suggestedEntry(date, exercise, set),
            lastTime = lastTimeText(log, exercise, date),
            onSave = { entry ->
                actions.saveSet(date, exercise, set, entry)
                close()
            },
            onRemove = {
                actions.clearSet(date, exercise, set)
                close()
            },
            onCancel = ::close,
        )
    }
}

private val shortDate = DateTimeFormatter.ofPattern("EEE d MMM")

/** "Tue 15 Dec · 12, 12, 10 reps · Red band" for the last time [exercise] was done. */
internal fun lastTimeText(log: WorkoutLog, exercise: Exercise, before: LocalDate): String? {
    val (date, sets) = log.previousSession(exercise.name, before) ?: return null
    val details = describeSets(sets.toSortedMap().values) ?: "${sets.size} set${if (sets.size == 1) "" else "s"}"
    return "${date.format(shortDate)} · $details"
}

@Composable
internal fun SetDetails(
    exercise: Exercise,
    set: Int,
    existing: SetEntry?,
    suggested: SetEntry,
    lastTime: String?,
    onSave: (SetEntry) -> Unit,
    onRemove: () -> Unit,
    onCancel: () -> Unit,
) {
    val timed = exercise.isTimed
    var amount by remember { mutableIntStateOf((if (timed) suggested.seconds else suggested.reps) ?: 0) }
    var band by remember { mutableStateOf(suggested.band) }

    Column(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
    ) {
        Text("SET $set OF ${exercise.sets}", style = AresType.Label, color = AresColors.Volt)
        Text(exercise.name.uppercase(), style = AresType.Headline.copy(fontSize = 28.sp), color = AresColors.Text, modifier = Modifier.padding(top = 4.dp))
        Text("Plan: ${exercise.prescription}", style = AresType.Small, color = AresColors.Muted, modifier = Modifier.padding(top = 4.dp))
        if (lastTime != null) {
            Text(
                "Last time: $lastTime",
                style = AresType.Small,
                color = AresColors.Volt,
                modifier = Modifier.padding(top = 12.dp).clip(RoundedCornerShape(12.dp)).background(AresColors.Volt.copy(alpha = 0.1f)).padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        Eyebrow(if (timed) "SECONDS" else "REPS", Modifier.padding(top = 20.dp, bottom = 8.dp))
        Stepper(
            value = amount,
            step = if (timed) 5 else 1,
            unit = if (timed) "seconds" else "reps",
            onChange = { amount = it.coerceIn(0, 999) },
        )

        Eyebrow("BAND", Modifier.padding(top = 20.dp, bottom = 8.dp))
        BandPicker(band) { band = it }

        Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AresButton(
                if (existing != null) "Remove set" else "Cancel",
                modifier = Modifier.weight(1f),
                onClick = if (existing != null) onRemove else onCancel,
            )
            AresButton(
                "Save",
                modifier = Modifier.weight(1f),
                primary = true,
                onClick = { onSave(if (timed) SetEntry(seconds = amount, band = band) else SetEntry(reps = amount, band = band)) },
            )
        }
    }
}

@Composable
internal fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    Text(text, style = AresType.Label, color = AresColors.Muted, modifier = modifier)
}

/** A number with − and + buttons. [compact] makes it fit half the sheet's width. */
@Composable
internal fun Stepper(value: Int, step: Int, unit: String, modifier: Modifier = Modifier, compact: Boolean = false, onChange: (Int) -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 16.dp else 20.dp))
            .background(AresColors.Surface2)
            .padding(if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepButton("−", "Fewer $unit", primary = false, compact) { onChange(value - step) }
        Text(
            "$value",
            style = AresType.Headline.copy(fontSize = if (compact) 30.sp else 44.sp),
            color = AresColors.Text,
            modifier = Modifier.weight(1f).semantics { contentDescription = "$value $unit" },
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        StepButton("+", "More $unit", primary = true, compact) { onChange(value + step) }
    }
}

@Composable
private fun StepButton(symbol: String, label: String, primary: Boolean, compact: Boolean, onClick: () -> Unit) {
    val tap = rememberHaptic(HapticFeedbackType.SegmentFrequentTick)
    Box(
        Modifier
            .size(if (compact) 42.dp else 54.dp)
            .clip(RoundedCornerShape(if (compact) 12.dp else 15.dp))
            .background(if (primary) AresColors.Volt else AresColors.Surface)
            .clickable(onClickLabel = label, role = Role.Button) {
                tap()
                onClick()
            }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Text(symbol, color = if (primary) AresColors.OnVolt else AresColors.Text, fontSize = if (compact) 22.sp else 26.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun BandPicker(selected: Band?, onSelect: (Band?) -> Unit) {
    val tap = rememberHaptic()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        (listOf<Band?>(null) + Band.entries).forEach { band ->
            val isSelected = band == selected
            Column(
                Modifier
                    .width(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.RadioButton) {
                        if (!isSelected) tap()
                        onSelect(band)
                    }
                    .semantics { this.selected = isSelected }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .border(2.dp, if (isSelected) AresColors.Volt else Color.Transparent, CircleShape)
                        .padding(5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (band == null) {
                        Box(Modifier.size(30.dp).border(1.5.dp, AresColors.Muted, CircleShape), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(width = 18.dp, height = 1.5.dp).background(AresColors.Muted))
                        }
                    } else {
                        BandSwatch(band, Modifier.size(30.dp))
                    }
                }
                Text(
                    band?.label ?: "None",
                    style = AresType.Small.copy(fontSize = 11.sp),
                    color = if (isSelected) AresColors.Text else AresColors.Muted,
                    modifier = Modifier.padding(top = 3.dp).height(16.dp),
                )
            }
        }
    }
}

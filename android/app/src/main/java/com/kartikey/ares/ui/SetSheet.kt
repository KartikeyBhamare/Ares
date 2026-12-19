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
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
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
    accent: Color,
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
            accent = accent,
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
    accent: Color,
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
        Text(exercise.name, color = AresColors.Text, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "Set $set of ${exercise.sets} · plan ${exercise.prescription}",
            color = AresColors.Muted,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 2.dp),
        )
        if (lastTime != null) {
            Text(
                "Last time: $lastTime",
                color = accent,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }

        Eyebrow(if (timed) "SECONDS" else "REPS", Modifier.padding(top = 20.dp, bottom = 8.dp))
        Stepper(
            value = amount,
            step = if (timed) 5 else 1,
            accent = accent,
            unit = if (timed) "seconds" else "reps",
            onChange = { amount = it.coerceIn(0, 999) },
        )

        Eyebrow("BAND", Modifier.padding(top = 20.dp, bottom = 8.dp))
        BandPicker(band, accent) { band = it }

        Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(
                if (existing != null) "Remove set" else "Cancel",
                modifier = Modifier.weight(1f),
                onClick = if (existing != null) onRemove else onCancel,
            )
            PillButton(
                "Save",
                modifier = Modifier.weight(1f),
                background = accent,
                contentColor = AresColors.OnAccent,
                onClick = { onSave(if (timed) SetEntry(seconds = amount, band = band) else SetEntry(reps = amount, band = band)) },
            )
        }
    }
}

@Composable
private fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    Text(text, color = AresColors.Muted, fontSize = 12.sp, letterSpacing = 1.sp, modifier = modifier)
}

@Composable
private fun Stepper(value: Int, step: Int, accent: Color, unit: String, onChange: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AresColors.Surface2)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepButton("−", "Fewer $unit") { onChange(value - step) }
        Text(
            "$value",
            color = AresColors.Text,
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.weight(1f).semantics { contentDescription = "$value $unit" },
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        StepButton("+", "More $unit", accent) { onChange(value + step) }
    }
}

@Composable
private fun StepButton(symbol: String, label: String, color: Color = AresColors.Text, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(AresColors.Surface)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Text(symbol, color = color, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun BandPicker(selected: Band?, accent: Color, onSelect: (Band?) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        (listOf<Band?>(null) + Band.entries).forEach { band ->
            val isSelected = band == selected
            Column(
                Modifier
                    .width(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.RadioButton) { onSelect(band) }
                    .semantics { this.selected = isSelected }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .border(2.dp, if (isSelected) accent else Color.Transparent, CircleShape)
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
                    color = if (isSelected) AresColors.Text else AresColors.Muted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 3.dp).height(16.dp),
                )
            }
        }
    }
}

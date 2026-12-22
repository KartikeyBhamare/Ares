package com.kartikey.ares.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartikey.ares.data.Exercise
import com.kartikey.ares.data.Target
import kotlinx.coroutines.launch
import java.time.DayOfWeek

/** A bottom sheet in the app's style. [content] gets a function that slides it away. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AresSheet(onDismiss: () -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AresColors.Surface,
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 14.dp).size(36.dp, 4.dp).clip(RoundedCornerShape(99.dp)).background(AresColors.Line))
        },
    ) { content(close) }
}

/**
 * Adds an exercise to [day]'s plan, or edits [existing].
 *
 * @param takenNames the other exercises on that day; two can't share a name, as sets are saved by name.
 * @param onDelete shown as "Remove exercise" when editing.
 */
@Composable
internal fun ExerciseEditor(
    day: DayOfWeek,
    existing: Exercise?,
    takenNames: Set<String>,
    onSave: (Exercise) -> Unit,
    onDelete: (() -> Unit)?,
    onCancel: () -> Unit,
) {
    val confirm = rememberHaptic(HapticFeedbackType.Confirm)
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var timed by remember { mutableStateOf(existing?.isTimed ?: false) }
    var sets by remember { mutableIntStateOf(existing?.sets ?: 3) }
    var reps by remember { mutableIntStateOf((existing?.target as? Target.Reps)?.count ?: 12) }
    var seconds by remember { mutableIntStateOf((existing?.target as? Target.Seconds)?.count ?: 30) }

    val trimmed = name.trim()
    val duplicate = takenNames.any { it.equals(trimmed, ignoreCase = true) }
    val canSave = trimmed.isNotEmpty() && !duplicate

    SheetColumn {
        Text("EVERY ${day.displayName().uppercase()}", style = AresType.Label, color = AresColors.Volt)
        Text(
            if (existing == null) "ADD EXERCISE" else "EDIT EXERCISE",
            style = AresType.Headline.copy(fontSize = 28.sp),
            color = AresColors.Text,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
        )

        AresTextField(
            value = name,
            onValueChange = { name = it.take(60) },
            label = "Exercise name",
            placeholder = "e.g. Push-ups",
            error = if (duplicate) "$trimmed is already on ${day.displayName()}" else null,
        )

        Eyebrow("TYPE", Modifier.padding(top = 18.dp, bottom = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("Reps", selected = !timed, Modifier.weight(1f)) { timed = false }
            Choice("Timed", selected = timed, Modifier.weight(1f)) { timed = true }
        }

        Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Eyebrow("SETS", Modifier.padding(bottom = 8.dp))
                Stepper(sets, step = 1, unit = "sets", compact = true) { sets = it.coerceIn(1, Exercise.MAX_SETS) }
            }
            Column(Modifier.weight(1f)) {
                if (timed) {
                    Eyebrow("SECONDS", Modifier.padding(bottom = 8.dp))
                    Stepper(seconds, step = 5, unit = "seconds", compact = true) { seconds = it.coerceIn(5, Exercise.MAX_SECONDS) }
                } else {
                    Eyebrow("REPS", Modifier.padding(bottom = 8.dp))
                    Stepper(reps, step = 1, unit = "reps", compact = true) { reps = it.coerceIn(1, Exercise.MAX_REPS) }
                }
            }
        }
        if (existing != null && existing.name != trimmed && trimmed.isNotEmpty()) {
            Text(
                "Renaming starts a new history for this exercise.",
                style = AresType.Small,
                color = AresColors.Muted,
                modifier = Modifier.padding(top = 12.dp),
            )
        }

        Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AresButton("Cancel", Modifier.weight(1f), onClick = onCancel)
            AresButton(
                if (existing == null) "Add" else "Save",
                Modifier.weight(1f),
                primary = true,
                enabled = canSave,
            ) {
                confirm()
                onSave(Exercise(trimmed, sets, if (timed) Target.Seconds(seconds) else Target.Reps(reps)))
            }
        }
        if (onDelete != null) {
            Text(
                "Remove exercise",
                style = AresType.Button,
                color = AresColors.Error,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) {
                        confirm()
                        onDelete()
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

/** Names what [day] is for, e.g. "Push day". A blank name shows as "Workout" or "Rest day". */
@Composable
internal fun DayNameEditor(day: DayOfWeek, current: String, onSave: (String) -> Unit, onCancel: () -> Unit) {
    var title by remember { mutableStateOf(current) }
    SheetColumn {
        Text("EVERY ${day.displayName().uppercase()}", style = AresType.Label, color = AresColors.Volt)
        Text("NAME THIS DAY", style = AresType.Headline.copy(fontSize = 28.sp), color = AresColors.Text, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        AresTextField(value = title, onValueChange = { title = it.take(40) }, label = "Day name", placeholder = "e.g. Push day, Legs, Cardio")
        Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AresButton("Cancel", Modifier.weight(1f), onClick = onCancel)
            AresButton("Save", Modifier.weight(1f), primary = true) { onSave(title.trim()) }
        }
    }
}

@Composable
internal fun SheetColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        content = content,
    )
}

@Composable
internal fun AresTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    error: String? = null,
    /** More than one line: for longer text, typed in sentences. */
    multiline: Boolean = false,
    enabled: Boolean = true,
    supporting: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label) },
        placeholder = { Text(placeholder, color = AresColors.Faint) },
        singleLine = !multiline,
        minLines = if (multiline) 7 else 1,
        maxLines = if (multiline) 14 else 1,
        isError = error != null,
        supportingText = (error ?: supporting)?.let { { Text(it) } },
        textStyle = if (multiline) AresType.Body.copy(fontSize = 15.sp) else AresType.Title,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = if (multiline) {
            KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
        } else {
            KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done)
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = AresColors.Text,
            unfocusedTextColor = AresColors.Text,
            focusedContainerColor = AresColors.Surface2,
            unfocusedContainerColor = AresColors.Surface2,
            focusedBorderColor = AresColors.Volt,
            unfocusedBorderColor = Color.Transparent,
            focusedLabelColor = AresColors.Volt,
            unfocusedLabelColor = AresColors.Muted,
            cursorColor = AresColors.Volt,
            disabledTextColor = AresColors.Muted,
            disabledContainerColor = AresColors.Surface2,
            disabledBorderColor = Color.Transparent,
            disabledLabelColor = AresColors.Faint,
            focusedSupportingTextColor = AresColors.Muted,
            unfocusedSupportingTextColor = AresColors.Muted,
            errorBorderColor = AresColors.Error,
            errorContainerColor = AresColors.Surface2,
            errorTextColor = AresColors.Text,
            errorLabelColor = AresColors.Error,
            errorSupportingTextColor = AresColors.Error,
            errorCursorColor = AresColors.Error,
        ),
    )
}

@Composable
private fun Choice(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val background by animateColorAsState(if (selected) AresColors.Volt else AresColors.Surface2, label = "choice")
    val tap = rememberHaptic()
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(role = Role.RadioButton) {
                if (!selected) tap()
                onClick()
            }
            .semantics { this.selected = selected }
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = AresType.Button, color = if (selected) AresColors.OnVolt else AresColors.Text)
    }
}

package com.kartikey.ares.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartikey.ares.PlanBuilderState
import com.kartikey.ares.data.ClaudeHandoff
import com.kartikey.ares.data.DayPlan
import com.kartikey.ares.data.PlanBuilder
import java.time.DayOfWeek

private const val EXAMPLE = "Mon, push: push-ups 3x12, band chest press 3x10, plank 3x30s\n" +
    "Wed, legs: squats 4x10, lunges 3x12\n" +
    "Fri: same as Monday\n\n" +
    "Or describe it: \"bands only, 3 days a week, 40 minutes\""

/**
 * Builds the whole week from written text with Gemini: write or paste, wait, then check the
 * result before it replaces the plan.
 *
 * @param replacing whether there's a plan already, which this would replace.
 */
@Composable
fun PlanBuilderSheet(
    state: PlanBuilderState,
    replacing: Boolean,
    onTextChange: (String) -> Unit,
    onBuild: () -> Unit,
    onAskedClaude: () -> Unit,
    onClaudeReply: (reply: String?, quiet: Boolean) -> Boolean,
    onEditText: () -> Unit,
    onUse: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    AresSheet(onDismiss = onClose) { close ->
        // Back from the Claude app: read its reply off the clipboard as soon as Ares has focus again.
        val focused = LocalWindowInfo.current.isWindowFocused
        var leftAres by remember { mutableStateOf(false) }
        LaunchedEffect(focused) {
            if (!focused) {
                leftAres = true
            } else if (leftAres && (state as? PlanBuilderState.Writing)?.askedClaude == true) {
                leftAres = false
                onClaudeReply(context.clipboardText(), true)
            }
        }
        SheetColumn {
            PlanBuilderContent(
                state, replacing, onTextChange, onBuild, onEditText, onUse, onCancel = close,
                onAskClaude = { if (context.askClaude(state.text.trim())) onAskedClaude() },
                onPasteClaude = { onClaudeReply(context.clipboardText(), false) },
            )
        }
    }
}

/** Sends the text to the Claude app with Ares's instructions. False when there's no Claude app. */
private fun Context.askClaude(text: String): Boolean {
    val prompt = ClaudeHandoff.prompt(text)
    val share = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, prompt)
        .setPackage(ClaudeHandoff.CLAUDE_PACKAGE)
    try {
        startActivity(share)
        return true
    } catch (e: ActivityNotFoundException) {
        // Claude doesn't take shared text: copy it, open Claude, and the person pastes it.
    }
    val open = packageManager.getLaunchIntentForPackage(ClaudeHandoff.CLAUDE_PACKAGE)
    if (open == null) {
        Toast.makeText(this, "Install the Claude app first, and sign in to it.", Toast.LENGTH_LONG).show()
        return false
    }
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Ares plan request", prompt))
    startActivity(open)
    Toast.makeText(this, "Copied. Paste it into a new Claude chat and send.", Toast.LENGTH_LONG).show()
    return true
}

private fun Context.clipboardText(): String? =
    getSystemService(ClipboardManager::class.java).primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()

/** What the sheet shows, without the sheet around it. */
@Composable
internal fun PlanBuilderContent(
    state: PlanBuilderState,
    replacing: Boolean,
    onTextChange: (String) -> Unit,
    onBuild: () -> Unit,
    onEditText: () -> Unit,
    onUse: () -> Unit,
    onCancel: () -> Unit,
    onAskClaude: () -> Unit = {},
    onPasteClaude: () -> Unit = {},
) {
    when (state) {
        is PlanBuilderState.Review -> Review(state, replacing, onEditText, onUse)
        else -> Write(state, onTextChange, onBuild, onCancel, onAskClaude, onPasteClaude)
    }
}

@Composable
private fun Write(
    state: PlanBuilderState,
    onTextChange: (String) -> Unit,
    onBuild: () -> Unit,
    onCancel: () -> Unit,
    onAskClaude: () -> Unit,
    onPasteClaude: () -> Unit,
) {
    val working = state is PlanBuilderState.Working
    val length = state.text.length
    Eyebrow("BUILD WITH AI")
    Text("WRITE YOUR WEEK", style = AresType.Headline.copy(fontSize = 28.sp), color = AresColors.Text, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
    Text(
        "Paste the routine you already follow, or describe what you want. Gemini (free) or your own Claude app turns it into each day's exercises, sets and reps.",
        style = AresType.Body,
        color = AresColors.Muted,
        modifier = Modifier.padding(bottom = 16.dp),
    )
    AresTextField(
        value = state.text,
        onValueChange = onTextChange,
        label = "Your week",
        placeholder = EXAMPLE,
        error = (state as? PlanBuilderState.Writing)?.error,
        multiline = true,
        enabled = !working,
        supporting = if (length > PlanBuilder.MAX_TEXT_LENGTH * 3 / 4) "$length / ${PlanBuilder.MAX_TEXT_LENGTH}" else null,
    )
    if (working) {
        Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(color = AresColors.Volt, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
            Text(
                "Gemini is reading your plan. This can take up to a minute.",
                style = AresType.Small,
                color = AresColors.Muted,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
    Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AresButton("Cancel", Modifier.weight(1f), onClick = onCancel)
        AresButton(
            if (working) "Building…" else "Build plan",
            Modifier.weight(1f),
            primary = true,
            enabled = !working && state.text.isNotBlank(),
            onClick = onBuild,
        )
    }
    Text(
        "OR USE YOUR CLAUDE APP",
        style = AresType.Label,
        color = AresColors.Faint,
        modifier = Modifier.padding(top = 22.dp, bottom = 8.dp),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AresButton("Ask Claude", Modifier.weight(1f), enabled = !working && state.text.isNotBlank(), onClick = onAskClaude)
        AresButton("Paste Claude's reply", Modifier.weight(1f), enabled = !working, onClick = onPasteClaude)
    }
    Text(
        if ((state as? PlanBuilderState.Writing)?.askedClaude == true) {
            "In Claude, send the message, then tap Copy under its reply and come back. Ares picks the plan up from there."
        } else {
            "Uses your own Claude plan: Ares hands your week to the Claude app, and you copy its reply back."
        },
        style = AresType.Small,
        color = AresColors.Muted,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun Review(state: PlanBuilderState.Review, replacing: Boolean, onEditText: () -> Unit, onUse: () -> Unit) {
    val plan = state.plan
    val exercises = plan.days.values.sumOf { it.exercises.size }
    val days = plan.days.values.count { !it.isRest }
    Eyebrow("YOUR NEW PLAN")
    Text("CHECK IT OVER", style = AresType.Headline.copy(fontSize = 28.sp), color = AresColors.Text, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
    Text(
        "${count(exercises, "exercise")} across ${count(days, "day")}. You can change anything later with the pencils on the Workout tab.",
        style = AresType.Body,
        color = AresColors.Muted,
        modifier = Modifier.padding(bottom = 14.dp),
    )
    if (state.notes.isNotEmpty()) {
        Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).card(AresColors.Surface2, 18.dp).padding(14.dp)) {
            Eyebrow("FROM GEMINI", Modifier.padding(bottom = 6.dp))
            state.notes.forEach { Text(it, style = AresType.Small, color = AresColors.Text, modifier = Modifier.padding(top = 2.dp)) }
        }
    }
    Column(Modifier.fillMaxWidth().card(AresColors.Surface2, 18.dp).padding(horizontal = 14.dp)) {
        DayOfWeek.entries.forEachIndexed { i, day ->
            if (i > 0) HorizontalDivider(color = AresColors.Line, thickness = 1.dp)
            DayPreview(day, plan.forDay(day))
        }
    }
    if (replacing) {
        Text(
            "This replaces your current weekly plan. Your logged workouts stay.",
            style = AresType.Small,
            color = AresColors.Muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
        )
    }
    Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AresButton("Edit text", Modifier.weight(1f), onClick = onEditText)
        AresButton("Use this plan", Modifier.weight(1f), primary = true, onClick = onUse)
    }
}

@Composable
private fun DayPreview(day: DayOfWeek, plan: DayPlan) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(AresColors.focusColor(day)))
            Text(day.displayName().uppercase(), style = AresType.Label, color = AresColors.focusTint(day), modifier = Modifier.padding(start = 8.dp))
            Text(
                plan.displayTitle,
                style = AresType.Title,
                color = if (plan.isRest) AresColors.Faint else AresColors.Text,
                modifier = Modifier.padding(start = 10.dp).weight(1f),
                maxLines = 1,
            )
        }
        plan.exercises.forEach { exercise ->
            Row(Modifier.padding(start = 16.dp, top = 6.dp)) {
                Text(exercise.name, style = AresType.Body, color = AresColors.Text, modifier = Modifier.weight(1f))
                Text(exercise.goal(), style = AresType.Small, color = AresColors.Muted, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

private fun count(n: Int, word: String) = "$n $word${if (n == 1) "" else "s"}"


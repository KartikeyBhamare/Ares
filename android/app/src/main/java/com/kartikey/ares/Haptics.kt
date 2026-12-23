package com.kartikey.ares

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings

/**
 * The app's vibrations. Each is the phone's own short "click" or "tick" effect where it has one,
 * which feels like a single crisp click instead of a buzz; older phones get a very short pulse.
 */
class Haptics(context: Context) {

    /** How a tap in the app feels, from lightest to firmest. */
    enum class Feel {
        /** Steppers, which can be tapped many times in a row. */
        Light,

        /** Tabs, days, weeks and choices. */
        Tap,

        /** Holding a set to open its details. */
        LongPress,

        /** Saving, removing, or using Claude's plan. */
        Confirm,

        /** Something that didn't work, such as a clipboard that isn't a plan. */
        Reject,
    }

    private val resolver = context.applicationContext.contentResolver

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }

    /** A tap in the app's screens. Off when the phone's touch feedback is turned off. */
    fun feel(feel: Feel) {
        if (!touchFeedbackOn()) return
        when (feel) {
            Feel.Light -> click(TICK, 0.5f, VibrationEffect.EFFECT_TICK)
            Feel.Tap -> click(CLICK, 0.45f, VibrationEffect.EFFECT_TICK)
            Feel.LongPress -> click(CLICK, 0.8f, VibrationEffect.EFFECT_CLICK)
            Feel.Confirm -> click(CLICK, 0.7f, VibrationEffect.EFFECT_CLICK)
            Feel.Reject -> pattern(listOf(CLICK to 0.5f, CLICK to 0.5f), gapMs = 70, VibrationEffect.EFFECT_DOUBLE_CLICK)
        }
    }

    /** A set ticked: one firm click. */
    fun tick() = click(CLICK, 0.9f, VibrationEffect.EFFECT_CLICK)

    /** A set un-ticked: a lighter tick, so undoing feels different from logging. */
    fun untick() = click(TICK, 0.7f, VibrationEffect.EFFECT_TICK)

    /** A timer ran out: three firm clicks, easy to notice mid-exercise without a long buzz. */
    fun timerDone() = pattern(listOf(CLICK to 1f, CLICK to 1f, CLICK to 1f), gapMs = 140, VibrationEffect.EFFECT_HEAVY_CLICK)

    /** The day's workout finished: clicks that grow stronger. */
    fun celebrate() = pattern(listOf(CLICK to 0.4f, CLICK to 0.7f, CLICK to 1f), gapMs = 90, VibrationEffect.EFFECT_DOUBLE_CLICK)

    private fun click(primitive: Int, scale: Float, predefined: Int) = pattern(listOf(primitive to scale), gapMs = 0, predefined)

    /**
     * Plays [clicks] as the phone's click primitives where it has them (Android 11+ with a good
     * motor); otherwise its [predefined] effect (Android 10+); otherwise a very short pulse.
     */
    private fun pattern(clicks: List<Pair<Int, Float>>, gapMs: Int, predefined: Int) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val effect = when {
            Build.VERSION.SDK_INT >= 30 && v.areAllPrimitivesSupported(*clicks.map { it.first }.distinct().toIntArray()) ->
                VibrationEffect.startComposition().apply {
                    clicks.forEachIndexed { i, (primitive, scale) -> addPrimitive(primitive, scale, if (i == 0) 0 else gapMs) }
                }.compose()
            Build.VERSION.SDK_INT >= 29 -> VibrationEffect.createPredefined(predefined)
            else -> VibrationEffect.createOneShot(12L * clicks.size, VibrationEffect.DEFAULT_AMPLITUDE)
        }
        runCatching { v.vibrate(effect) }
    }

    private fun touchFeedbackOn(): Boolean =
        Settings.System.getInt(resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0

    private companion object {
        val CLICK = if (Build.VERSION.SDK_INT >= 30) VibrationEffect.Composition.PRIMITIVE_CLICK else 0
        val TICK = if (Build.VERSION.SDK_INT >= 30) VibrationEffect.Composition.PRIMITIVE_TICK else 0
    }
}

package com.kartikey.ares

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** The app's vibration patterns. */
class Haptics(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }

    /** A short, firm buzz when a set is ticked (60 ms, as in the old app). */
    fun tick() = vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))

    /** A lighter tap when a set is un-ticked, so undoing feels different from logging. */
    fun untick() = vibrate(
        if (Build.VERSION.SDK_INT >= 29) VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
        else VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE),
    )

    /** Two strong pulses when a timer runs out, easy to feel mid-exercise. */
    fun timerDone() = vibrate(VibrationEffect.createWaveform(longArrayOf(0, 220, 140, 220), -1))

    /** A quick rising pattern for finishing the day's workout. */
    fun celebrate() = vibrate(VibrationEffect.createWaveform(longArrayOf(0, 50, 70, 50, 70, 180), -1))

    private fun vibrate(effect: VibrationEffect) {
        val v = vibrator ?: return
        if (v.hasVibrator()) v.vibrate(effect)
    }
}

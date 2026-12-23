package com.kartikey.ares

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import java.lang.ref.WeakReference

/**
 * The app's vibrations, all made of one single tick: the same tick the phone's keyboard makes.
 * Every phone tunes that one to feel crisp, while the "click" effects some phones don't have turn
 * into their default long buzz. It follows the phone's touch-feedback setting.
 */
class Haptics(context: Context) {

    /** What a tap in the app is for. All are one tick except [Reject], a double tick. */
    enum class Feel { Light, Tap, LongPress, Confirm, Reject }

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }

    fun feel(feel: Feel) = if (feel == Feel.Reject) ticks(2, gapMs = 90) else ticks(1)

    /** A set ticked. */
    fun tick() = ticks(1)

    /** A set un-ticked. */
    fun untick() = ticks(1)

    /** A timer ran out: three ticks, alongside the chime. */
    fun timerDone() = ticks(3, gapMs = 130)

    /** The day's workout finished. */
    fun celebrate() = ticks(3, gapMs = 90)

    private fun ticks(count: Int, gapMs: Long = 0) {
        val view = screen?.get()
        if (view == null) {
            // No screen (shouldn't happen while the app is open): the shortest pulse the motor can make.
            val v = vibrator ?: return
            if (v.hasVibrator()) runCatching { v.vibrate(VibrationEffect.createOneShot(8, VibrationEffect.DEFAULT_AMPLITUDE)) }
            return
        }
        repeat(count) { i ->
            if (i == 0) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            } else {
                view.postDelayed({ view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }, gapMs * i)
            }
        }
    }

    companion object {
        private var screen: WeakReference<View>? = null

        /** The app's window, which plays the ticks. Set by [MainActivity]. */
        fun attach(view: View) {
            screen = WeakReference(view)
        }
    }
}

package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator

/** A short, rising buzz that says "well done": three taps, each stronger than the one before. */
object HappyVibration {
    /** Stillness and taps in turn, in milliseconds, and the strength of each out of 255. */
    private val TIMINGS = longArrayOf(0, 25, 70, 30, 70, 45)
    private val STRENGTHS = intArrayOf(0, 110, 0, 170, 0, 255)

    /** Gaps between the taps in milliseconds, and their strength out of 1, where the phone can play crisp taps. */
    private const val GAP_MS = 70
    private val TAP_STRENGTHS = floatArrayOf(0.5f, 0.75f, 1f)

    /** Plays it on [context]'s phone; a phone without a vibrator stays still. */
    fun play(context: Context) {
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        if (!vibrator.hasVibrator()) return
        vibrator.vibrate(effect(vibrator))
    }

    private fun effect(vibrator: Vibrator): VibrationEffect {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)
        ) {
            val composition = VibrationEffect.startComposition()
            TAP_STRENGTHS.forEachIndexed { index, strength ->
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, strength, if (index == 0) 0 else GAP_MS)
            }
            return composition.compose()
        }
        return if (vibrator.hasAmplitudeControl()) {
            VibrationEffect.createWaveform(TIMINGS, STRENGTHS, -1)
        } else {
            VibrationEffect.createWaveform(TIMINGS, -1)
        }
    }
}

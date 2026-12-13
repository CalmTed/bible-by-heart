package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.os.Build
import android.os.Vibrator
import android.os.VibrationEffect

/** One short tick of the phone's motor, for a touch that starts something. */
object TapTick {
    private const val MILLIS = 12L

    /** Plays it on [context]'s phone; a phone without a vibrator stays still. */
    fun play(context: Context) {
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        if (!vibrator.hasVibrator()) return
        vibrator.vibrate(effect(vibrator))
    }

    private fun effect(vibrator: Vibrator): VibrationEffect {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)
        ) {
            return VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, STRENGTH)
                .compose()
        }
        return VibrationEffect.createOneShot(MILLIS, VibrationEffect.DEFAULT_AMPLITUDE)
    }

    private const val STRENGTH = 0.6f
}

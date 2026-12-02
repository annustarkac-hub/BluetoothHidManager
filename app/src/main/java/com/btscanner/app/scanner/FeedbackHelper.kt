package com.btscanner.app.scanner

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Short crisp beep + haptic tick on success; double buzz on error. */
class FeedbackHelper(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var toneGenerator: ToneGenerator? = null

    private fun tone(): ToneGenerator? {
        if (toneGenerator == null) {
            toneGenerator = try {
                ToneGenerator(AudioManager.STREAM_MUSIC, 90)
            } catch (e: RuntimeException) {
                null // audio HAL unavailable
            }
        }
        return toneGenerator
    }

    fun success(beep: Boolean, vibrate: Boolean) {
        if (beep) tone()?.startTone(ToneGenerator.TONE_PROP_BEEP, 80)
        if (vibrate) vibrator?.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    fun error(vibrate: Boolean) {
        if (vibrate) {
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 60, 80, 60), -1))
        }
    }

    fun release() {
        toneGenerator?.release()
        toneGenerator = null
    }
}

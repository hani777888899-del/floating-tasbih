package com.floatingtasbih.app

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class SoundAndHaptics(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var toneGenerator: ToneGenerator? = null

    fun performTapFeedback(vibrationEnabled: Boolean, soundEnabled: Boolean, roundCompleted: Boolean) {
        if (vibrationEnabled) {
            vibrate(roundCompleted)
        }
        if (soundEnabled) {
            playClick(roundCompleted)
        }
    }

    private fun vibrate(roundCompleted: Boolean) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (roundCompleted) {
                    val timings = longArrayOf(0, 70, 60, 120)
                    val amplitudes = intArrayOf(0, 190, 0, 255)
                    vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
                } else {
                    vib.vibrate(VibrationEffect.createOneShot(28, 130))
                }
            } else {
                @Suppress("DEPRECATION")
                if (roundCompleted) {
                    vib.vibrate(longArrayOf(0, 70, 60, 120), -1)
                } else {
                    vib.vibrate(28)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun playClick(roundCompleted: Boolean) {
        try {
            if (toneGenerator == null) {
                toneGenerator = ToneGenerator(AudioManager.STREAM_SYSTEM, 45)
            }
            if (roundCompleted) {
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 120)
            } else {
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 28)
            }
        } catch (_: Exception) {
        }
    }

    fun release() {
        try {
            toneGenerator?.release()
            toneGenerator = null
        } catch (_: Exception) {
        }
    }
}

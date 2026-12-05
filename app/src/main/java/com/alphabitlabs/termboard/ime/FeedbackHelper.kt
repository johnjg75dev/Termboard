package com.alphabitlabs.termboard.ime

import android.content.Context
import android.media.MediaPlayer
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.alphabitlabs.termboard.R

/** Haptic + sound feedback. Replaces inline code in the old IME. */
class FeedbackHelper(private val context: Context) {

    var soundEnabled: Boolean = false
    var vibrateEnabled: Boolean = true
    var vibrateMs: Int = 1

    fun onPress() {
        if (soundEnabled) playSound()
        if (vibrateEnabled) vibrate()
    }

    private fun playSound() {
        try {
            MediaPlayer.create(context, R.raw.keypress_sound)?.apply {
                setOnCompletionListener { it.release() }
                start()
            }
        } catch (_: Exception) { /* best-effort */ }
    }

    private fun vibrate() {
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION") context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(vibrateMs.toLong(), VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION") vibrator?.vibrate(vibrateMs.toLong())
            }
        } catch (_: Exception) { /* best-effort */ }
    }
}

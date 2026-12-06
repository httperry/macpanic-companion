package com.macpanic.companion

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent

/**
 * Unified detector for simultaneous Volume Up + Volume Down presses.
 *
 * - Screen ON: receives exact key down/up events from PanicAccessibilityService.
 * - Screen OFF: receives relative volume directions (+1/-1) from ScreenOffVolumeService's MediaSession.
 *
 * Distinguishes:
 * - Single simultaneous press -> 1 pulse vibration (+ optional "hide" trigger)
 * - Double simultaneous press within 500ms -> 2 pulse vibration (+ optional "kill" trigger)
 */
object BothButtonDetector {

    private const val SIMULTANEOUS_PAIR_WINDOW_MS = 220L
    private const val DOUBLE_PRESS_WINDOW_MS = 500L
    private const val COOLDOWN_MS = 220L

    private val handler = Handler(Looper.getMainLooper())
    private var pendingSingleRunnable: Runnable? = null

    // Screen-ON key tracking
    private var volUpHeld = false
    private var volDownHeld = false
    private var volUpDownAt = 0L
    private var volDownDownAt = 0L

    // Screen-OFF direction tracking
    private var screenOffUpAt = 0L
    private var screenOffDownAt = 0L

    private var cooldownUntil = 0L

    @Synchronized
    fun onAccessibilityKeyEvent(context: Context, event: KeyEvent) {
        val code = event.keyCode
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) return
        if (!PanicConfig.isEnabled(context)) return

        val now = SystemClock.uptimeMillis()

        if (event.action == KeyEvent.ACTION_UP) {
            if (code == KeyEvent.KEYCODE_VOLUME_UP) volUpHeld = false
            if (code == KeyEvent.KEYCODE_VOLUME_DOWN) volDownHeld = false
            return
        }

        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) return

        if (code == KeyEvent.KEYCODE_VOLUME_UP) {
            volUpHeld = true
            volUpDownAt = now
            PanicConfig.setLastRaw(context, "Last raw input: Screen-ON VolUp down")
            if ((volDownHeld || now - volDownDownAt <= SIMULTANEOUS_PAIR_WINDOW_MS) && now >= cooldownUntil) {
                volDownDownAt = 0L
                volUpDownAt = 0L
                cooldownUntil = now + COOLDOWN_MS
                onSimultaneousPress(context.applicationContext, "Screen-ON")
            }
        } else {
            volDownHeld = true
            volDownDownAt = now
            PanicConfig.setLastRaw(context, "Last raw input: Screen-ON VolDown down")
            if ((volUpHeld || now - volUpDownAt <= SIMULTANEOUS_PAIR_WINDOW_MS) && now >= cooldownUntil) {
                volUpDownAt = 0L
                volDownDownAt = 0L
                cooldownUntil = now + COOLDOWN_MS
                onSimultaneousPress(context.applicationContext, "Screen-ON")
            }
        }
    }

    @Synchronized
    fun onScreenOffVolumeDirection(context: Context, direction: Int) {
        if (!PanicConfig.isEnabled(context)) return
        if (direction == 0) return

        val now = SystemClock.uptimeMillis()
        if (direction > 0) {
            screenOffUpAt = now
            PanicConfig.setLastRaw(context, "Last raw input: Screen-OFF VolUp (+1)")
            if (now - screenOffDownAt <= SIMULTANEOUS_PAIR_WINDOW_MS && now >= cooldownUntil) {
                screenOffUpAt = 0L
                screenOffDownAt = 0L
                cooldownUntil = now + COOLDOWN_MS
                onSimultaneousPress(context.applicationContext, "Screen-OFF")
            }
        } else {
            screenOffDownAt = now
            PanicConfig.setLastRaw(context, "Last raw input: Screen-OFF VolDown (-1)")
            if (now - screenOffUpAt <= SIMULTANEOUS_PAIR_WINDOW_MS && now >= cooldownUntil) {
                screenOffUpAt = 0L
                screenOffDownAt = 0L
                cooldownUntil = now + COOLDOWN_MS
                onSimultaneousPress(context.applicationContext, "Screen-OFF")
            }
        }
    }

    @Synchronized
    private fun onSimultaneousPress(appContext: Context, source: String) {
        val existing = pendingSingleRunnable
        if (existing != null) {
            handler.removeCallbacks(existing)
            pendingSingleRunnable = null
            fire(appContext, isDouble = true, source = source)
        } else {
            val runnable = Runnable {
                synchronized(this@BothButtonDetector) {
                    pendingSingleRunnable = null
                    fire(appContext, isDouble = false, source = source)
                }
            }
            pendingSingleRunnable = runnable
            handler.postDelayed(runnable, DOUBLE_PRESS_WINDOW_MS)
        }
    }

    fun simulate(context: Context, isDouble: Boolean) {
        fire(context.applicationContext, isDouble = isDouble, source = "Test")
    }

    private fun fire(appContext: Context, isDouble: Boolean, source: String) {
        PanicConfig.recordDetection(appContext, isDouble = isDouble, source = source)

        if (PanicConfig.isHapticEnabled(appContext)) {
            vibrate(appContext, isDouble = isDouble)
        }

        if (PanicConfig.isRelayEnabled(appContext)) {
            TriggerSender.send(appContext, if (isDouble) "kill" else "hide")
        }
    }

    private fun vibrate(context: Context, isDouble: Boolean) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

        if (vibrator == null || !vibrator.hasVibrator()) return

        if (isDouble) {
            // Double strong pulse for Hide + Force Quit.
            vibrator.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0L, 90L, 80L, 130L), -1)
            )
        } else {
            // Single crisp pulse for Hide.
            vibrator.vibrate(
                VibrationEffect.createOneShot(75L, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        }
    }
}

package com.macpanic.companion

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class PanicAccessibilityService : AccessibilityService() {

    private data class KeyPress(val key: Char, val uptimeMs: Long)

    private val recentPresses = ArrayDeque<KeyPress>()
    private val sequenceWindowMs = 1500L

    private var volUpHeld = false
    private var volDownHeld = false
    private var simultaneousFired = false

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Key combinations are handled directly in onKeyEvent.
    }

    override fun onInterrupt() {
        recentPresses.clear()
        volUpHeld = false
        volDownHeld = false
        simultaneousFired = false
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return super.onKeyEvent(event)
        }

        if (!PanicConfig.isEnabled(this)) {
            return super.onKeyEvent(event)
        }

        val killCombo = PanicConfig.getKillCombo(this)
        val hideCombo = PanicConfig.getHideCombo(this)
        val consumeKeys = PanicConfig.shouldConsumeKeys(this)

        if (event.action == KeyEvent.ACTION_UP) {
            if (code == KeyEvent.KEYCODE_VOLUME_UP) volUpHeld = false
            if (code == KeyEvent.KEYCODE_VOLUME_DOWN) volDownHeld = false
            if (!volUpHeld && !volDownHeld) {
                simultaneousFired = false
            }
            return if (consumeKeys) true else super.onKeyEvent(event)
        }

        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) {
            return if (consumeKeys) true else super.onKeyEvent(event)
        }

        if (code == KeyEvent.KEYCODE_VOLUME_UP) volUpHeld = true
        if (code == KeyEvent.KEYCODE_VOLUME_DOWN) volDownHeld = true

        // Handle simultaneous Vol Up + Vol Down if either action uses BOTH.
        if (volUpHeld && volDownHeld && !simultaneousFired) {
            if (killCombo == PanicConfig.COMBO_BOTH) {
                simultaneousFired = true
                recentPresses.clear()
                fireAction("kill")
                return if (consumeKeys) true else super.onKeyEvent(event)
            } else if (hideCombo == PanicConfig.COMBO_BOTH) {
                simultaneousFired = true
                recentPresses.clear()
                fireAction("hide")
                return if (consumeKeys) true else super.onKeyEvent(event)
            }
        }

        val now = SystemClock.uptimeMillis()
        while (recentPresses.isNotEmpty() && now - recentPresses.first().uptimeMs > sequenceWindowMs) {
            recentPresses.removeFirst()
        }

        val ch = if (code == KeyEvent.KEYCODE_VOLUME_UP) 'U' else 'D'
        recentPresses.addLast(KeyPress(ch, now))
        while (recentPresses.size > 6) {
            recentPresses.removeFirst()
        }

        val sequence = buildString {
            for (press in recentPresses) append(press.key)
        }

        if (killCombo != PanicConfig.COMBO_BOTH && sequence.endsWith(killCombo)) {
            recentPresses.clear()
            fireAction("kill")
        } else if (hideCombo != PanicConfig.COMBO_BOTH && sequence.endsWith(hideCombo)) {
            recentPresses.clear()
            fireAction("hide")
        }

        return if (consumeKeys) true else super.onKeyEvent(event)
    }

    private fun fireAction(action: String) {
        if (PanicConfig.isHapticEnabled(this)) {
            vibrateFeedback(isKill = action == "kill")
        }
        TriggerSender.send(this, action)
    }

    private fun vibrateFeedback(isKill: Boolean) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

        if (vibrator == null || !vibrator.hasVibrator()) return

        if (isKill) {
            // Double crisp pulse for Force Quit.
            vibrator.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0, 50, 60, 80), -1)
            )
        } else {
            // Single short pulse for Hide.
            vibrator.vibrate(
                VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        }
    }
}

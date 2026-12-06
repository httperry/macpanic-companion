package com.macpanic.companion

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class PanicAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Key combinations are handled directly in onKeyEvent.
    }

    override fun onInterrupt() {
        // Nothing to tear down.
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return super.onKeyEvent(event)
        }

        BothButtonDetector.onAccessibilityKeyEvent(this, event)

        return if (PanicConfig.isEnabled(this) && PanicConfig.shouldConsumeKeys(this)) {
            true
        } else {
            super.onKeyEvent(event)
        }
    }
}

package com.mira.companion
import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/** Only presses system buttons on request. It does not read the screen. */
class Control : AccessibilityService() {
    override fun onServiceConnected() { live = this }
    override fun onDestroy() { live = null; super.onDestroy() }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    companion object { var live: Control? = null }
}

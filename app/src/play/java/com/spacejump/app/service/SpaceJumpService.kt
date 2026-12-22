package com.spacejump.app.service

/**
 * Play-edition placeholder. The real AccessibilityService implementation exists only
 * in the Full source set and is not packaged into the Play APK.
 */
class SpaceJumpService {
    companion object {
        @Volatile
        var instance: SpaceJumpService? = null
            private set
    }

    fun turnOffAccess() = Unit
    fun stopSession() = Unit
    fun reloadPaymentApps() = Unit

    fun startSession(): String =
        "Cross-app automation is not available in Nexora Play."
}

package com.spacejump.app.phone

import com.spacejump.app.model.Move
import com.spacejump.app.model.Screen

/** Deterministic baseline policy. Consequential screen targets are additionally checked by Guard. */
enum class ActionDecision { ALLOW, REQUIRE_USER_CONFIRMATION, DENY }

object ActionPolicy {
    fun decide(move: Move): ActionDecision = when {
        move is Move.Launch && move.app.isBlank() -> ActionDecision.DENY
        move.markedSensitive -> ActionDecision.REQUIRE_USER_CONFIRMATION
        move is Move.Type && move.submit -> ActionDecision.REQUIRE_USER_CONFIRMATION
        else -> ActionDecision.ALLOW
    }

    fun confirmationLabel(move: Move): String = when (move) {
        is Move.Type -> if (move.submit) "Submit the entered text" else "Enter the requested text"
        is Move.Tap -> "Tap the selected control"
        is Move.TapAt -> "Tap the selected screen location"
        else -> move.label
    }

    /** Never automate text that appears to contain credentials or payment secrets. */
    fun isNeverAutomated(move: Move, screen: Screen): Boolean {
        if (move !is Move.Type) return false
        if (move.text.length > 2000) return true
        val credentialPattern = Regex(
            "(?i)(password|passcode|one[ -]?time[ -]?password|\\\\botp\\\\b|cvv|cvc|card number|upi pin|mpin)"
        )
        return credentialPattern.containsMatchIn(move.text)
    }
}

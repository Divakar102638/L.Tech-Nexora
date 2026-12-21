package com.spacejump.app.phone

import com.spacejump.app.model.Move
import com.spacejump.app.model.Screen

/** Pure action policy shared by product editions. A model proposal is not user authorization. */
enum class ActionDecision { ALLOW, REQUIRE_USER_CONFIRMATION, DENY }

object ActionPolicy {
    fun decide(move: Move): ActionDecision = when (move) {
        is Move.Plan, is Move.Reply, is Move.Finish, is Move.Pause -> ActionDecision.ALLOW
        is Move.Launch -> if (move.app.isBlank()) ActionDecision.DENY else ActionDecision.ALLOW
        is Move.Search, is Move.Split, is Move.Tap, is Move.TapAt, is Move.Type,
        is Move.Scroll, Move.Back, Move.Home, Move.Recents -> ActionDecision.REQUIRE_USER_CONFIRMATION
    }

    fun confirmationLabel(move: Move): String = when (move) {
        is Move.Search -> "Search ${move.app} for “${move.query.take(80)}”"
        is Move.Tap -> "Tap the selected screen control"
        is Move.TapAt -> "Tap a screen location"
        is Move.Type -> if (move.submit) "Enter text and submit" else "Enter text"
        is Move.Scroll -> "Scroll ${move.dir.name.lowercase()}"
        is Move.Split -> "Open ${move.app} in split screen"
        Move.Back -> "Go back"
        Move.Home -> "Go to Home"
        Move.Recents -> "Open recent apps"
        is Move.Launch -> "Open ${move.app}"
        else -> move.label
    }

    /** Credential-like text is never eligible for automated entry. */
    fun isNeverAutomated(move: Move, screen: Screen): Boolean {
        if (move is Move.Type && move.text.length > 2000) return true
        if (move is Move.Type && Regex("(?i)(password|passcode|one.time.password|otp|cvv|card number)").containsMatchIn(move.text)) return true
        return false
    }
}

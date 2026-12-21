package com.spacejump.app.phone

import com.spacejump.app.model.Dir
import com.spacejump.app.model.Move
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionPolicyTest {
    @Test fun informationalMovesAreAllowed() {
        assertEquals(ActionDecision.ALLOW, ActionPolicy.decide(Move.Reply("Hello")))
        assertEquals(ActionDecision.ALLOW, ActionPolicy.decide(Move.Plan("Open the app")))
        assertEquals(ActionDecision.ALLOW, ActionPolicy.decide(Move.Finish("Done")))
        assertEquals(ActionDecision.ALLOW, ActionPolicy.decide(Move.Pause(500)))
    }

    @Test fun appLaunchRequiresARealAppName() {
        assertEquals(ActionDecision.ALLOW, ActionPolicy.decide(Move.Launch("Maps")))
        assertEquals(ActionDecision.DENY, ActionPolicy.decide(Move.Launch(" ")))
    }

    @Test fun deviceMutationsRequireExplicitConfirmation() {
        val moves = listOf(
            Move.Tap(1), Move.TapAt(50, 50), Move.Type("hello"),
            Move.Type("hello", submit = true), Move.Scroll(Dir.DOWN),
            Move.Search("YouTube", "music"), Move.Split("Calculator"),
            Move.Back, Move.Home, Move.Recents
        )
        moves.forEach { move ->
            assertEquals(move.toString(), ActionDecision.REQUIRE_USER_CONFIRMATION, ActionPolicy.decide(move))
        }
    }

    @Test fun credentialLikeAndOversizedTextAreNeverAutomated() {
        assertTrue(ActionPolicy.isNeverAutomated(Move.Type("password"), emptyScreen()))
        assertTrue(ActionPolicy.isNeverAutomated(Move.Type("123456", submit = true), emptyScreen()))
        assertFalse(ActionPolicy.isNeverAutomated(Move.Type("Hello Divakar"), emptyScreen()))
        assertTrue(ActionPolicy.isNeverAutomated(Move.Type("x".repeat(2001)), emptyScreen()))
    }

    private fun emptyScreen() = com.spacejump.app.model.Screen(
        widthPx = 1, heightPx = 1, elements = emptyList(), appLabel = "", pkg = "",
        keyboard = false, jpeg = null, takenAt = 0L, pkgs = emptyList()
    )
}

package com.spacejump.app.phone

import com.spacejump.app.model.Move
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionPolicyTest {
    @Test fun informationalAndNavigationMovesAreAllowedByBaselinePolicy() {
        listOf(
            Move.Reply("Hello"), Move.Plan("Open the app"), Move.Finish("Done"),
            Move.Pause(500), Move.Launch("Maps"), Move.Tap(1), Move.Scroll(com.spacejump.app.model.Dir.DOWN),
            Move.Search("YouTube", "music"), Move.Split("Calculator"), Move.Back, Move.Home, Move.Recents
        ).forEach { assertEquals(it.toString(), ActionDecision.ALLOW, ActionPolicy.decide(it)) }
    }

    @Test fun blankLaunchIsDenied() {
        assertEquals(ActionDecision.DENY, ActionPolicy.decide(Move.Launch(" ")))
    }

    @Test fun explicitlySensitiveAndSubmitMovesRequireConfirmation() {
        assertEquals(ActionDecision.REQUIRE_USER_CONFIRMATION, ActionPolicy.decide(Move.Tap(1, sensitive = true)))
        assertEquals(ActionDecision.REQUIRE_USER_CONFIRMATION, ActionPolicy.decide(Move.TapAt(50, 50, sensitive = true)))
        assertEquals(ActionDecision.REQUIRE_USER_CONFIRMATION, ActionPolicy.decide(Move.Type("hello", sensitive = true)))
        assertEquals(ActionDecision.REQUIRE_USER_CONFIRMATION, ActionPolicy.decide(Move.Type("hello", submit = true)))
    }

    @Test fun credentialLikeAndOversizedTextAreNeverAutomated() {
        assertTrue(ActionPolicy.isNeverAutomated(Move.Type("password"), emptyScreen()))
        assertTrue(ActionPolicy.isNeverAutomated(Move.Type("send OTP 123456"), emptyScreen()))
        assertTrue(ActionPolicy.isNeverAutomated(Move.Type("enter CVV"), emptyScreen()))
        assertFalse(ActionPolicy.isNeverAutomated(Move.Type("Hello Divakar"), emptyScreen()))
        assertTrue(ActionPolicy.isNeverAutomated(Move.Type("x".repeat(2001)), emptyScreen()))
    }

    private fun emptyScreen() = com.spacejump.app.model.Screen(
        widthPx = 1, heightPx = 1, elements = emptyList(), appLabel = "", pkg = "",
        keyboard = false, jpeg = null, takenAt = 0L, pkgs = emptyList()
    )
}

package com.spacejump.app.phone

import com.spacejump.app.agent.AppMatch
import com.spacejump.app.model.Move
import com.spacejump.app.model.Screen
import kotlinx.coroutines.delay

class PhoneException(message: String) : Exception(message)

/**
 * Shared boundary between the voice/AI agent and device-specific actions.
 *
 * Implementations must enforce platform and user-consent rules themselves. The planner is
 * untrusted input: never treat a model-generated Move as authorization to perform an action.
 */
interface PhoneActions {
    suspend fun capture(includeImage: Boolean): Screen
    suspend fun perform(move: Move, screen: Screen)
    suspend fun fingerprint(): Int
    suspend fun waitQuiet()

    /** A screenshot of the screen as it is now, or null when it can't be taken. */
    suspend fun screenshot(): ByteArray? = null

    /** The names of the apps that can be opened. */
    suspend fun appNames(): List<String> = emptyList()

    /** The apps that can be opened, with their packages. */
    suspend fun installedApps(): List<AppMatch.App> = appNames().map { AppMatch.App(it, it) }

    /** Closes the app in front (through the recent apps screen) and goes home. */
    suspend fun closeFrontApp(selfPkg: String) {
        perform(Move.Home, capture(includeImage = false))
    }

    /** Closes at most [max] recent-app cards and returns the number closed. */
    suspend fun dismissRecentCards(selfPkg: String, max: Int): Int = 0

    /** Waits until the screen differs from [from], for at most [ms]. */
    suspend fun waitChange(from: Int, ms: Long): Boolean {
        var left = ms
        while (left > 0) {
            if (fingerprint() != from) return true
            delay(100)
            left -= 100
        }
        return fingerprint() != from
    }
}

/** Compatibility name retained while existing Full-edition code migrates to PhoneActions. */
typealias PhoneControl = PhoneActions

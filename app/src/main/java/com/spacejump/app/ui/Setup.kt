package com.spacejump.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.spacejump.app.BuildConfig
import com.spacejump.app.data.SecretStore
import com.spacejump.app.service.SpaceJumpService

object Setup {
    val total: Int get() = if (BuildConfig.NEXORA_FULL_EDITION) 3 else 2

    fun accessibilityOn() = BuildConfig.NEXORA_FULL_EDITION && SpaceJumpService.instance != null

    fun micAllowed(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun keySaved(secrets: SecretStore) = secrets.openRouterKey.isNotBlank()

    fun missing(context: Context, secrets: SecretStore): List<String> = buildList {
        if (BuildConfig.NEXORA_FULL_EDITION && !accessibilityOn()) add("turn on Accessibility")
        if (!micAllowed(context)) add("allow the microphone")
        if (!keySaved(secrets)) add("add your OpenRouter key")
    }
}

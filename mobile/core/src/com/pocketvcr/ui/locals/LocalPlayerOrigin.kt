package com.pocketvcr.ui.locals

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import com.pocketvcr.ui.takeover.PlayerOrigin

/**
 * Provides the navigator's origin from the navigation host, which keeps the sleeve only when the player opens.
 */
internal val LocalPlayerOrigin: ProvidableCompositionLocal<PlayerOrigin> =
  staticCompositionLocalOf { error("No PlayerOrigin provided") }

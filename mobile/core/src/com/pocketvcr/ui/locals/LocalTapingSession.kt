package com.pocketvcr.ui.locals

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import com.pocketvcr.ui.taping.TapingSession

/**
 * Provides the navigator's session from the navigation host, so it outlives the screen that begins a run.
 */
internal val LocalTapingSession: ProvidableCompositionLocal<TapingSession> =
  staticCompositionLocalOf { error("No TapingSession provided") }

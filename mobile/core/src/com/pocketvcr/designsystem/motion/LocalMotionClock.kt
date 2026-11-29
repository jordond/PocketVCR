package com.pocketvcr.designsystem.motion

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Frozen at time zero when nothing provides a clock, so previews are stable.
 */
internal val LocalMotionClock: ProvidableCompositionLocal<MotionClock> =
  staticCompositionLocalOf { FrozenMotionClock() }

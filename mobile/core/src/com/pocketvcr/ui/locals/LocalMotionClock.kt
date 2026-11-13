package com.pocketvcr.ui.locals

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import com.pocketvcr.ui.ktx.FrozenMotionClock
import com.pocketvcr.ui.ktx.MotionClock

/** Frozen at time zero when nothing provides a clock, so previews are stable. */
val LocalMotionClock: ProvidableCompositionLocal<MotionClock> =
  staticCompositionLocalOf { FrozenMotionClock() }

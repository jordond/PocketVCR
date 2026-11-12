package app.bekindrewind.ui.locals

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import app.bekindrewind.ui.ktx.FrozenMotionClock
import app.bekindrewind.ui.ktx.MotionClock

/** Frozen at time zero when nothing provides a clock, so previews are stable. */
val LocalMotionClock: ProvidableCompositionLocal<MotionClock> =
  staticCompositionLocalOf { FrozenMotionClock() }

package com.pocketvcr.designsystem.theme

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

internal enum class Ground {
  Paper,
  Night,
  Takeover,
  Screen,
  DeckTakeover,
  FormatTakeover,
  SleeveTakeover,
  SoundTakeover,
  Counter,
  Aisle,
  Till,
}

internal val Ground.colors: Colors
  get() =
    when (this) {
      Ground.Paper -> PaperColors
      Ground.Night -> NightColors
      Ground.Takeover -> TakeoverColors
      Ground.Screen -> ScreenColors
      Ground.DeckTakeover -> DeckTakeoverColors
      Ground.FormatTakeover -> FormatTakeoverColors
      Ground.SleeveTakeover -> SleeveTakeoverColors
      Ground.SoundTakeover -> SoundTakeoverColors
      Ground.Counter -> CounterColors
      Ground.Aisle -> AisleColors
      Ground.Till -> TillColors
    }

internal val LocalGround: ProvidableCompositionLocal<Ground> = staticCompositionLocalOf { Ground.Paper }

/**
 * Replaces the night of a [Ground.Night] screen when set. Only the web frame sets it, so the web app sits on the
 * landing page's yellow. It reaches only the first ground under it: every ground gives null to what it holds.
 */
internal val LocalNightGround: ProvidableCompositionLocal<Ground?> = staticCompositionLocalOf { null }

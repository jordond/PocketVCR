package com.pocketvcr.ui.theme

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

enum class Ground {
  Paper,
  Night,
  Takeover,
  Screen,

  /** The takeover that follows a pack's purchase, one ground per kind of pack. */
  DeckTakeover,
  FormatTakeover,
  SleeveTakeover,
  SoundTakeover,
}

val Ground.colors: Colors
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
    }

val LocalGround: ProvidableCompositionLocal<Ground> = staticCompositionLocalOf { Ground.Paper }

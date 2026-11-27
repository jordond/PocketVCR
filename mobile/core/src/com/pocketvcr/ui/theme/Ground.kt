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

  /** The settings screen: the shop's counter, where the groups stand as cards. */
  Counter,

  /** The shelf and the video grid: the aisle of the shop, where the tapes stand. */
  Aisle,

  /** The store, a category and the sale pages: the till, where things are bought. */
  Till,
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
      Ground.Counter -> CounterColors
      Ground.Aisle -> AisleColors
      Ground.Till -> TillColors
    }

val LocalGround: ProvidableCompositionLocal<Ground> = staticCompositionLocalOf { Ground.Paper }

/**
 * The ground a [Ground.Night] screen stands on in place of the night, when one is given. Null, the default, keeps the
 * night. Only the web frame gives one, so the web app sits on the landing page's yellow. It reaches only the
 * first ground under it: every ground gives null to what it holds.
 */
val LocalNightGround: ProvidableCompositionLocal<Ground?> = staticCompositionLocalOf { null }

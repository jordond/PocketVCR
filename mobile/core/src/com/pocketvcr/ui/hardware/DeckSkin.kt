package com.pocketvcr.ui.hardware

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

internal enum class WellCover {
  Lid,
  Carriage,
  Flap,
  Door,
  Shutter,

  // A smoked window the tape slides in behind from the left, through a gate that lifts.
  Side,
}

internal enum class CounterStyle {
  Digits,
  Drums,
  Timecode,
}

internal enum class DeckStrip {
  Plain,

  // Draws a record button and a zoom rocker that do nothing.
  Camera,
  Meters,
}

/**
 * [flapEdge] colours the solid strip along the foot of a flap's window. [jogWheel] draws rewind and fast forward as the
 * two halves of one jog wheel, after the play key. A null [shape] takes the theme's small shape.
 */
@Immutable
internal class DeckSkin(
  val face: Color,
  val bevel: Color,
  val wellFrame: Color,
  val cover: WellCover,
  val displayGround: Color,
  val displayGlow: Color,
  val keys: KeySkin,
  val print: Color,
  val lightOn: Color,
  val lightOff: Color,
  val playKeys: KeySkin = keys,
  val counter: CounterStyle = CounterStyle.Digits,
  val strip: DeckStrip = DeckStrip.Plain,
  val flapEdge: Color = bevel,
  val cheeks: Color? = null,
  val feet: Boolean = true,
  val footColor: Color = HardwareColors.slot,
  val ears: Boolean = false,
  val jogWheel: Boolean = false,
  val shape: Shape? = null,
)

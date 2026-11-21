package com.pocketvcr.ui.theme

import androidx.compose.ui.graphics.Color

enum class SleeveColor(
  val fill: Color,
  val content: Color,
) {
  Magenta(Palette.magenta, Palette.white),
  Teal(Palette.teal, Palette.white),
  Yellow(Palette.yellow, Palette.ink),
  InkSoft(Palette.inkSoft, Palette.white),
  Orange(Palette.orange, Palette.ink),
  Lime(Palette.lime, Palette.ink),
}

/**
 * The colour that floods the screen as a tape in this sleeve goes into the deck: the sleeve's own,
 * or magenta for the ink sleeve, which would not show against the ink the flood clears to.
 */
val SleeveColor.wash: Color
  get() = if (this == SleeveColor.InkSoft) Palette.magenta else fill

private const val RedWeight = 0.213f
private const val GreenWeight = 0.715f
private const val BlueWeight = 0.072f

/**
 * The fill of a sleeve whose video is missing: the sleeve's colour with the saturation removed,
 * using the same weights as a saturation colour matrix so it matches a desaturated thumbnail.
 */
val SleeveColor.fadedFill: Color
  get() {
    val grey = RedWeight * fill.red + GreenWeight * fill.green + BlueWeight * fill.blue
    return Color(grey, grey, grey)
  }

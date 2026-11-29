package com.pocketvcr.designsystem.theme

import androidx.compose.ui.graphics.Color

internal enum class SleeveColor(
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
 * The ink sleeve floods magenta: its own colour would not show against the ink the flood clears to.
 */
internal val SleeveColor.wash: Color
  get() = if (this == SleeveColor.InkSoft) Palette.magenta else fill

private const val RedWeight = 0.213f
private const val GreenWeight = 0.715f
private const val BlueWeight = 0.072f

/**
 * The weights of a saturation colour matrix, so a missing video's sleeve matches a desaturated thumbnail.
 */
internal val SleeveColor.fadedFill: Color
  get() {
    val grey = RedWeight * fill.red + GreenWeight * fill.green + BlueWeight * fill.blue
    return Color(grey, grey, grey)
  }

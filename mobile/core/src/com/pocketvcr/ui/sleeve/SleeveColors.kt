package com.pocketvcr.ui.sleeve

import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.designsystem.theme.SleeveColor

internal val Sleeve.color: SleeveColor
  get() =
    when (this) {
      Sleeve.Magenta -> SleeveColor.Magenta
      Sleeve.Teal -> SleeveColor.Teal
      Sleeve.Yellow -> SleeveColor.Yellow
      Sleeve.InkSoft -> SleeveColor.InkSoft
      Sleeve.Orange -> SleeveColor.Orange
      Sleeve.Lime -> SleeveColor.Lime
    }

/**
 * Gives the sleeve that has this colour.
 */
internal val SleeveColor.sleeve: Sleeve
  get() = Sleeve.entries.first { it.color == this }

/**
 * Gives each of [count] videos that play its colour, in play order. Video 1 takes [sleeve]'s colour, and the rest take
 * the other colours in turn, starting after it. Past six videos the other colours come round again, so only video 1
 * has the sleeve's colour.
 */
internal fun partColors(
  sleeve: Sleeve,
  count: Int,
): List<SleeveColor> {
  val all = Sleeve.entries
  val others = List(all.size - 1) { all[(sleeve.ordinal + 1 + it).mod(all.size)] }
  return List(count) { index -> if (index == 0) sleeve.color else others[(index - 1).mod(others.size)].color }
}

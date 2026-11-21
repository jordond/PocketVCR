package com.pocketvcr.ui.theme

import com.pocketvcr.core.domain.tape.Sleeve

val Sleeve.color: SleeveColor
  get() =
    when (this) {
      Sleeve.Magenta -> SleeveColor.Magenta
      Sleeve.Teal -> SleeveColor.Teal
      Sleeve.Yellow -> SleeveColor.Yellow
      Sleeve.InkSoft -> SleeveColor.InkSoft
      Sleeve.Orange -> SleeveColor.Orange
      Sleeve.Lime -> SleeveColor.Lime
    }

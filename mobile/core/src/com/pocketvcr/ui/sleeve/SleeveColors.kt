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

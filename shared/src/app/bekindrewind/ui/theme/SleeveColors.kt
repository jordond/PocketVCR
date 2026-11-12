package app.bekindrewind.ui.theme

import app.bekindrewind.core.domain.tape.Sleeve

val Sleeve.color: SleeveColor
  get() =
    when (this) {
      Sleeve.Magenta -> SleeveColor.Magenta
      Sleeve.Teal -> SleeveColor.Teal
      Sleeve.Yellow -> SleeveColor.Yellow
      Sleeve.InkSoft -> SleeveColor.InkSoft
    }

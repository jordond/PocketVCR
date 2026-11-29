package com.pocketvcr.ui.hardware

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import com.pocketvcr.ui.hardware.television.TipMotion

internal enum class TelevisionTop {
  None,
  Handle,

  // Lights while the tape plays.
  Tally,
}

internal enum class TelevisionStand {
  Feet,
  Legs,

  // Stands on nothing: the television and the deck under it are one box.
  Joined,
  Hinge,
  Screws,
}

internal enum class TelevisionChin {
  Speaker,
  Dials,
  Sockets,
  Knobs,
}

internal enum class TubeShape {
  Rental,
  Round,
  Flat,
  Monitor,
}

/**
 * A null [lightOn] or [shadow] takes the theme's primary, and a null [shape] the theme's large shape. A null [lampOn]
 * or [lampOff] takes the power light's colours. A [viewfinder] adds a battery gauge and the tape's date to the
 * on-screen display, as a camera's screen has.
 */
@Immutable
internal class TelevisionSkin(
  val body: Color,
  val detail: Color,
  val print: Color,
  val lightOn: Color? = null,
  val lightOff: Color = HardwareColors.powerLightOff,
  val shadow: Color? = null,
  val top: TelevisionTop = TelevisionTop.None,
  val stand: TelevisionStand = TelevisionStand.Feet,
  val chin: TelevisionChin = TelevisionChin.Speaker,
  val plate: Color? = null,
  val tube: TubeShape = TubeShape.Rental,
  val bezel: Color? = null,
  val shape: Shape? = null,
  val lampOn: Color? = null,
  val lampOff: Color? = null,
  val viewfinder: Boolean = false,
  val tip: TipMotion = TipMotion.Wobble,
)

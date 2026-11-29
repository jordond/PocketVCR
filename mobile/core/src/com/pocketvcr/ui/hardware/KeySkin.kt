package com.pocketvcr.ui.hardware

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

internal enum class KeyShape {
  Soft,
  Piano,
  Pill,
  Square,
}

/**
 * [lip] shows under the cap, which travels down onto it. [travel] is a share of the Rental's travel.
 */
@Immutable
internal class KeySkin(
  val cap: Color,
  val capPressed: Color,
  val lip: Color,
  val outline: Color,
  val ink: Color,
  val inkOff: Color,
  val lightOn: Color,
  val lightOff: Color,
  val shape: KeyShape = KeyShape.Soft,
  val travel: Float = 1f,
  val capDead: Color = capPressed,
) {
  fun with(
    cap: Color = this.cap,
    ink: Color = this.ink,
    capPressed: Color = this.capPressed,
  ): KeySkin = KeySkin(cap, capPressed, lip, outline, ink, inkOff, lightOn, lightOff, shape, travel, capDead)
}

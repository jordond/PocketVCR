package com.pocketvcr.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/** How a deck pack draws its remote. */
@Immutable
class RemoteSkin(
  val body: Color,
  val outline: Color,
  val detail: Color,
  val print: Color,
  /** The words beside the keys. */
  val label: Color,
  val led: Color,
  val displayGround: Color,
  val displayGlow: Color,
  val keys: KeySkin,
  val meterOn: Color,
  val meterOff: Color,
  val stepKeys: KeySkin = keys,
  val speedKeys: KeySkin = keys,
  val resetKeys: KeySkin = keys,
  /** A deeper foot of its own colour, as the Rec Room's wood base is, or null for a remote with none. */
  val base: Color? = null,
  /** The body's outline, or null for the theme's large shape, which is the Rental's. */
  val shape: Shape? = null,
  /** Meter segments as tall bars, as a desk controller's are. */
  val tallMeter: Boolean = false,
  /** Wear is on a fader and not on two keys. */
  val wearFader: Boolean = false,
  /** A key beside the tape speed keys that turns the date on the picture on and off. */
  val stampKey: Boolean = false,
)

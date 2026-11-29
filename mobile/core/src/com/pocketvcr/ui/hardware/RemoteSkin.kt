package com.pocketvcr.ui.hardware

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/**
 * A [base] draws a deeper foot in its colour, as the Rec Room's wood base, and null draws none. A null [shape] takes
 * the theme's large shape. [wearFader] puts wear on a fader in place of its two keys. [stampKey] adds a key beside the
 * tape speed keys that turns the date on the picture on and off.
 */
@Immutable
internal class RemoteSkin(
  val body: Color,
  val outline: Color,
  val detail: Color,
  val print: Color,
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
  val base: Color? = null,
  val shape: Shape? = null,
  val tallMeter: Boolean = false,
  val wearFader: Boolean = false,
  val stampKey: Boolean = false,
)

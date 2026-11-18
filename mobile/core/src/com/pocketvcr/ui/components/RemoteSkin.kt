package com.pocketvcr.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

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
)

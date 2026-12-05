package com.pocketvcr.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle

@Immutable
internal data class DeckTypography(
  val tab: TextStyle,
  val statusTabbed: TextStyle,
  val readoutTabbed: TextStyle,
  val readoutLarge: TextStyle,
  val clock: TextStyle,
  val timecode: TextStyle,
)

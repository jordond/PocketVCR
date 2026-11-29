package com.pocketvcr.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
internal data class Borders(
  val thin: Dp = 2.dp,
  val regular: Dp = 3.dp,
  val bold: Dp = 4.dp,
)

internal val DefaultBorders = Borders()

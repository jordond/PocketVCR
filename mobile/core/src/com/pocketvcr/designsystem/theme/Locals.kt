package com.pocketvcr.designsystem.theme

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

internal val LocalColors: ProvidableCompositionLocal<Colors> =
  staticCompositionLocalOf { PaperColors }

internal val LocalTypography: ProvidableCompositionLocal<Typography> =
  staticCompositionLocalOf { error("Theme not provided: LocalTypography missing") }

internal val LocalShapes: ProvidableCompositionLocal<Shapes> =
  staticCompositionLocalOf { DefaultShapes }

internal val LocalSpacing: ProvidableCompositionLocal<Spacing> =
  staticCompositionLocalOf { DefaultSpacing }

internal val LocalSizes: ProvidableCompositionLocal<Sizes> =
  staticCompositionLocalOf { DefaultSizes }

internal val LocalBorders: ProvidableCompositionLocal<Borders> =
  staticCompositionLocalOf { DefaultBorders }

internal val LocalElevation: ProvidableCompositionLocal<Elevation> =
  staticCompositionLocalOf { DefaultElevation }

internal val LocalContentColor: ProvidableCompositionLocal<Color> = compositionLocalOf { Color.Unspecified }

internal val LocalTextStyle: ProvidableCompositionLocal<TextStyle> =
  compositionLocalOf { TextStyle.Default }

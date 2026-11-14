package com.pocketvcr.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class Sizes(
  val touchTarget: Dp = 48.dp,
  val controlSmall: Dp = 44.dp,
  val controlMedium: Dp = 52.dp,
  val controlLarge: Dp = 60.dp,
  val transport: Dp = controlMedium,
  val transportPlay: Dp = 64.dp,
  val iconSmall: Dp = 20.dp,
  val iconMedium: Dp = 22.dp,
  val iconPlay: Dp = 28.dp,
  val switchTrackWidth: Dp = 56.dp,
  val switchTrackHeight: Dp = 32.dp,
  val switchThumb: Dp = 20.dp,
  val checkbox: Dp = 28.dp,
  val radio: Dp = 28.dp,
  val radioDot: Dp = 12.dp,
  val sliderTrack: Dp = 14.dp,
  val sliderThumb: Dp = 30.dp,
  val swatch: Dp = 32.dp,
  val progressBar: Dp = 22.dp,
  val progressStripe: Dp = 12.dp,
  val spinner: Dp = 22.dp,
  val illustrationMin: Dp = 120.dp,
  val sticker: Dp = 92.dp,
  val stickerSmall: Dp = 60.dp,
  val sheetHandleWidth: Dp = 44.dp,
  val dialogMaxWidth: Dp = 360.dp,
  val snackbarMaxWidth: Dp = 480.dp,
  val deckKeyRow: Dp = touchTarget,
  val deckFoot: Dp = 8.dp,
  val deckFootWidth: Dp = 44.dp,
  val deckLight: Dp = 6.dp,
  val hardwareKeyLight: Dp = 14.dp,
  val televisionChin: Dp = 16.dp,
  val televisionLight: Dp = 8.dp,
  val televisionAerial: Dp = 40.dp,
  val remoteWidth: Dp = 340.dp,
  val remoteWindowWidth: Dp = 60.dp,
  val remoteLcd: Dp = 40.dp,
  val remoteStepKey: Dp = 76.dp,
  val remoteMeterSegment: Dp = 10.dp,
  val remoteMeterMark: Dp = 12.dp,
  val playerSidePanel: Dp = 315.dp,
  val playerTelevisionMax: Dp = 420.dp,
  val shelfThreeColumns: Dp = 600.dp,
  val shelfFourColumns: Dp = 840.dp,
  val gridFourColumns: Dp = 600.dp,
  val gridSixColumns: Dp = 840.dp,
  val gridTagOverhang: Dp = 6.dp,
)

internal val DefaultSizes = Sizes()

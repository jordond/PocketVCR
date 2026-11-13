package app.bekindrewind.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class Sizes(
  val touchTarget: Dp = 48.dp,
  val controlSmall: Dp = 44.dp,
  val controlMedium: Dp = 52.dp,
  val controlLarge: Dp = 60.dp,
  val transport: Dp = 56.dp,
  val transportCompact: Dp = controlMedium,
  val transportPlay: Dp = 80.dp,
  val transportPlayCompact: Dp = 64.dp,
  val iconSmall: Dp = 20.dp,
  val iconMedium: Dp = 22.dp,
  val iconLarge: Dp = 34.dp,
  val iconPlayCompact: Dp = 28.dp,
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
  val menuMinWidth: Dp = 200.dp,
  val snackbarMaxWidth: Dp = 480.dp,
  val deckSlot: Dp = 38.dp,
  val televisionStrip: Dp = 26.dp,
  val televisionStripWide: Dp = 44.dp,
  val televisionKnob: Dp = 22.dp,
  val televisionLight: Dp = 8.dp,
  val televisionGrille: Dp = 96.dp,
  val televisionGrilleDepth: Dp = 18.dp,
  val televisionAerial: Dp = 46.dp,
  val playerSidePanel: Dp = 320.dp,
  val shelfThreeColumns: Dp = 600.dp,
  val shelfFourColumns: Dp = 840.dp,
  val gridFourColumns: Dp = 600.dp,
  val gridSixColumns: Dp = 840.dp,
)

internal val DefaultSizes = Sizes()

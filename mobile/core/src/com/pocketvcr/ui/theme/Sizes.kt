package com.pocketvcr.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.pocketvcr.ui.locals.WindowClass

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
  val appIconTile: Dp = 120.dp,
  val sticker: Dp = 92.dp,
  val stickerSmall: Dp = 60.dp,
  val sheetHandleWidth: Dp = 44.dp,
  val dialogMaxWidth: Dp = 360.dp,
  val paneWidth: Dp = 412.dp,
  val paneSpacer: Dp = 24.dp,
  val formMaxWidth: Dp = 560.dp,
  val readingMaxWidth: Dp = 640.dp,
  val labelCassetteMax: Dp = 560.dp,
  val exportPreviewMax: Dp = 480.dp,
  val exportTapeBeside: Dp = 250.dp,
  val buttonMaxWidth: Dp = 280.dp,
  val panelWidth: Dp = 300.dp,
  val snackbarMaxWidth: Dp = 480.dp,
  val deckKeyRow: Dp = touchTarget,
  val deckWideMin: Dp = 520.dp,
  val deckTabletop: Dp = 372.dp,
  val takeoverCassetteMax: Dp = 360.dp,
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
  val shelfCellMin: Dp = 160.dp,
  val gridCellMin: Dp = 140.dp,
  val gridTagOverhang: Dp = 6.dp,
  val memberChip: DpSize = DpSize(28.dp, 22.dp),
  val memberChipGlyph: Dp = 16.dp,
  val storeThumb: Dp = 66.dp,
  val cardHero: Dp = 300.dp,
  val cardRow: Dp = 96.dp,
  val packPreview: Dp = 200.dp,
  val hardwarePreview: Dp = 260.dp,
  val sleeveSwatch: DpSize = DpSize(62.dp, 88.dp),
  val sleeveSample: Dp = 150.dp,
)

internal val DefaultSizes = Sizes()

private val LargeDialogMaxWidth = 440.dp

/** The sizes for a window of this class: a large window has room for a wider dialog. */
internal fun Sizes.forWindow(window: WindowClass): Sizes =
  if (window.large) copy(dialogMaxWidth = LargeDialogMaxWidth) else this

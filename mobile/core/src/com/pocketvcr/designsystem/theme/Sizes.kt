package com.pocketvcr.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.pocketvcr.designsystem.window.WindowClass

@Immutable
internal data class Sizes(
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
  val labelCase: Dp = 236.dp,
  val exportHeroWidth: Dp = 640.dp,
  val exportHeroHeight: Dp = 540.dp,
  val exportCopyHeight: Dp = 500.dp,
  val exportStage: Dp = 256.dp,
  val tapeToTape: Dp = 298.dp,
  val shapeCell: Dp = 68.dp,
  val shapeGlyphWidth: Dp = 28.dp,
  val shapeGlyphHeight: Dp = 22.dp,
  val shapeGlyphDash: Dp = 3.dp,
  val recLight: Dp = 9.dp,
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
  val deckTabIcon: Dp = 10.dp,
  val deckListTab: Dp = 15.dp,
  val hardwareKeyLight: Dp = 14.dp,
  val televisionChin: Dp = 16.dp,
  val televisionLight: Dp = 8.dp,
  val televisionTop: Dp = 17.dp,
  val remoteWidth: Dp = 340.dp,
  val remoteWindowWidth: Dp = 60.dp,
  val remoteLcd: Dp = 40.dp,
  val remoteStepKey: Dp = 76.dp,
  val remoteMeterSegment: Dp = 10.dp,
  val remoteMeterMark: Dp = 12.dp,
  val remoteIndexKey: Dp = 60.dp,
  val remoteBase: Dp = 6.dp,
  val playerSidePanel: Dp = 315.dp,
  val playerTelevisionMax: Dp = 420.dp,
  val shelfCellMin: Dp = 160.dp,
  val shelfViewSwitcher: Dp = 132.dp,
  val spine: DpSize = DpSize(36.dp, 168.dp),
  val shelfCaseMax: Dp = 840.dp,
  val spineBand: Dp = 22.dp,
  val spineGap: Dp = 4.dp,
  /**
   * Gap between the leaning tape and its neighbour before the tape tips onto it.
   */
  val spineLean: Dp = 26.dp,
  val spineSticker: Dp = 52.dp,
  val pulledSleeve: Dp = 240.dp,
  val caseCompartment: Dp = 192.dp,
  val caseFrame: Dp = 10.dp,
  val casePlank: Dp = 18.dp,
  val caseShade: Dp = 6.dp,
  val cardBand: Dp = 6.dp,
  val gridCellMin: Dp = 140.dp,
  /**
   * Width at which tape contents splits into two panes, and also the height both panes need.
   */
  val contentsBeside: Dp = 600.dp,
  val gridTagOverhang: Dp = 6.dp,
  val orderMark: Dp = 30.dp,
  val orderMarkOverhang: Dp = 8.dp,
  val pickedRing: Dp = 4.dp,
  val selectionBarFloat: Dp = 420.dp,
  val selectionBarRowHeight: Dp = 480.dp,
  val tapingCard: Dp = 420.dp,
  val memberChip: DpSize = DpSize(28.dp, 22.dp),
  val memberChipGlyph: Dp = 16.dp,
  val storeThumb: Dp = 66.dp,
  val cardHero: Dp = 300.dp,
  val cardRow: Dp = 96.dp,
  val packShowcase: Dp = 200.dp,
  val idleHardware: Dp = 260.dp,
  val membersShelfDeck: Dp = 160.dp,
  val sleeveSwatch: DpSize = DpSize(62.dp, 88.dp),
  val contentsRow: Dp = 64.dp,
  val contentsThumb: DpSize = DpSize(64.dp, 48.dp),
  val stripBlock: Dp = 82.dp,
  val stripBand: Dp = 10.dp,
  val stripMark: Dp = 22.dp,
  /**
   * Narrowest block of a video that plays: its number tag still fits.
   */
  val stripBlockMin: Dp = 48.dp,
  val stripBlockNarrow: Dp = 60.dp,
  val stripBlockPreparing: Dp = 96.dp,
  val stripRulerGap: Dp = 64.dp,
  val headTab: DpSize = DpSize(28.dp, 14.dp),
  val stripPathEdge: Dp = 6.dp,
  val stripNotchGap: Dp = 12.dp,
  val overviewStripe: Dp = 14.dp,
  val orderDot: Dp = 14.dp,
  val barAction: Dp = 64.dp,
  val trimHandle: Dp = 22.dp,
  val trimGrip: Dp = 28.dp,
  val trimPeek: Dp = 40.dp,
  val rowAction: Dp = 36.dp,
  val progressBarThin: Dp = 12.dp,
  val trimKey: Dp = 52.dp,
  val trimTrack: Dp = 28.dp,
  val dashLength: Dp = 6.dp,
  val dashGap: Dp = 5.dp,
  val trimTab: DpSize = DpSize(44.dp, 36.dp),
  val trimBar: Dp = 84.dp,
  val trimStripeLit: Dp = 6.dp,
  val trimStripeDark: Dp = 3.dp,
  val trimLandscapeHeight: Dp = 480.dp,
  val trimTelevision: Dp = 272.dp,
  val trimTelevisionLarge: Dp = 180.dp,
  val trimTelevisionWide: Dp = 680.dp,
  val trimPane: Dp = 412.dp,
  val trimLandscapePicture: Dp = 300.dp,
  val scrollFade: Dp = 28.dp,
  val sleeveSample: Dp = 150.dp,
  val groupBand: Dp = 44.dp,
  val groupAccent: Dp = 6.dp,
  val band: Dp = 32.dp,
  val colourBar: Dp = 14.dp,
  val previewStrip: Dp = 72.dp,
  val previewPictureMax: Dp = 320.dp,
  val pickNumber: Dp = 24.dp,
  val pickRemove: Dp = 28.dp,
  val pickRemoveIcon: Dp = 14.dp,
  val pickColourBar: Dp = 6.dp,
  val packBoxFloor: Dp = 92.dp,
  val packBoxDisplay: Dp = 108.dp,
  /**
   * Minimum width of a pack's slot on a category's shelf. Below it, the shelf drops a slot.
   */
  val packBoxSlotMin: Dp = 132.dp,
  val packBoxLabel: Dp = 34.dp,
  /**
   * Width a deck pack's own deck is laid out at before it shrinks to fit its box or thumbnail.
   */
  val packDeck: Dp = 160.dp,
  /**
   * Minimum width of a deck's display set drawn beside its box. Below it, the box is left out.
   */
  val displaySetMin: Dp = 200.dp,
  val signCord: Dp = 16.dp,
  val signCordInset: Dp = 40.dp,
  val doorSignHook: DpSize = DpSize(44.dp, 12.dp),
  val signBulb: Dp = 10.dp,
  val signBulbGap: Dp = 22.dp,
  val awningBand: Dp = 14.dp,
  val awningDrop: Dp = 20.dp,
  val awningScallop: Dp = 38.dp,
  val footStripLip: Dp = 9.dp,
  val receiptMax: Dp = 320.dp,
  val receiptTooth: DpSize = DpSize(24.dp, 12.dp),
  val barcode: DpSize = DpSize(180.dp, 34.dp),
  val baseboard: Dp = 10.dp,
  val carpetMin: Dp = 140.dp,
  val carpetRepeat: DpSize = DpSize(78.dp, 64.dp),
  val clockStepKey: Dp = 64.dp,
  val clockStepName: Dp = 96.dp,
  val osdTitle: Dp = 26.dp,
  val osdCount: Dp = 18.dp,
  val osdShadow: Dp = 2.dp,
  val holidayLights: Dp = 52.dp,
  val holidayBulb: DpSize = DpSize(11.dp, 17.dp),
  /**
   * The lights on the player and in Settings hang lower, with larger bulbs.
   */
  val holidayLightsTall: Dp = 60.dp,
  val holidayBulbTall: DpSize = DpSize(12.dp, 18.dp),
  /**
   * Gap from one bulb's start to the next along the wire.
   */
  val holidayBulbPitch: Dp = 46.dp,
  val snowbank: Dp = 90.dp,
  val snowbankHigh: Dp = 120.dp,
  /**
   * Height of a snow cap. Half of it overhangs the edge it sits on.
   */
  val snowCap: Dp = 22.dp,
  val snowCapCard: Dp = 140.dp,
  val snowDot: Dp = 4.dp,
)

internal val DefaultSizes = Sizes()

private val LargeDialogMaxWidth = 440.dp
private val LargeExportStage = 440.dp
private val LargeTapeToTape = 400.dp

internal fun Sizes.forWindow(window: WindowClass): Sizes =
  if (window.large) {
    copy(dialogMaxWidth = LargeDialogMaxWidth, exportStage = LargeExportStage, tapeToTape = LargeTapeToTape)
  } else {
    this
  }

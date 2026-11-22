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
  /** The shelf's view switcher, three icon segments. */
  val shelfViewSwitcher: Dp = 132.dp,
  /** A tape's spine in the Shelf view, and the parts of the wooden case it stands in. */
  val spine: DpSize = DpSize(36.dp, 168.dp),
  /** The widest the Shelf view's wooden case gets; on a wider window it is centred. */
  val shelfCaseMax: Dp = 840.dp,
  val spineBand: Dp = 22.dp,
  val spineGap: Dp = 4.dp,
  /** How far the leaning tape stands from its neighbour before it is tipped onto it. */
  val spineLean: Dp = 26.dp,
  val spineSticker: Dp = 52.dp,
  /** The widest the sleeve of a tape taken off the case is. */
  val pulledSleeve: Dp = 240.dp,
  val caseCompartment: Dp = 192.dp,
  val caseFrame: Dp = 10.dp,
  val casePlank: Dp = 18.dp,
  val caseShade: Dp = 6.dp,
  /** The band in the sleeve colour under a card's picture in the Grid view. */
  val cardBand: Dp = 6.dp,
  val gridCellMin: Dp = 140.dp,
  /** The width at which the tape contents screen splits into two panes, and the height at which it has room for both. */
  val contentsBeside: Dp = 600.dp,
  val gridTagOverhang: Dp = 6.dp,
  val orderMark: Dp = 30.dp,
  val orderMarkOverhang: Dp = 8.dp,
  val pickedRing: Dp = 4.dp,
  val selectionBarFloat: Dp = 420.dp,
  val selectionBarRowHeight: Dp = 480.dp,
  val leftOffThumb: DpSize = DpSize(56.dp, 42.dp),
  val leftOffListMax: Dp = 240.dp,
  val tapingCard: Dp = 420.dp,
  val memberChip: DpSize = DpSize(28.dp, 22.dp),
  val memberChipGlyph: Dp = 16.dp,
  val storeThumb: Dp = 66.dp,
  val cardHero: Dp = 300.dp,
  val cardRow: Dp = 96.dp,
  val packPreview: Dp = 200.dp,
  val hardwarePreview: Dp = 260.dp,
  val sleeveSwatch: DpSize = DpSize(62.dp, 88.dp),
  val sleeveBlockGap: Dp = 3.dp,
  val contentsRow: Dp = 64.dp,
  val contentsThumb: DpSize = DpSize(64.dp, 48.dp),
  val contentsPane: Dp = 412.dp,
  val rowAction: Dp = 36.dp,
  val progressBarThin: Dp = 12.dp,
  val trimKey: Dp = 52.dp,
  val trimTrack: Dp = 28.dp,
  val dashLength: Dp = 6.dp,
  /** The gap between the dashes of an empty place's outline (design-system.md section 4). */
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
  /** A pack's box on a shelf of the store's floor, and on the display shelf of a deck's page. */
  val packBoxFloor: Dp = 92.dp,
  val packBoxDisplay: Dp = 108.dp,
  /** The narrowest a pack's slot on a category's shelf gets before a slot is taken off the shelf. */
  val packBoxSlotMin: Dp = 132.dp,
  /** The white band at a box's foot that holds its name. */
  val packBoxLabel: Dp = 34.dp,
  /** The narrowest a deck's display set is drawn beside its box before the box is left out. */
  val displaySetMin: Dp = 200.dp,
  /** The plank of a shelf bay, between its rules. */
  val shelfPlank: Dp = 12.dp,
  /** The cords a hanging sign hangs by: how long they are and how far in from the sign's sides. */
  val signCord: Dp = 16.dp,
  val signCordInset: Dp = 40.dp,
  /** The hook and cords of the door sign, opposite the store's back button. */
  val doorSignHook: DpSize = DpSize(44.dp, 12.dp),
  /** A bulb of the store's sign, and the least room between two. */
  val signBulb: Dp = 10.dp,
  val signBulbGap: Dp = 22.dp,
  /** The band of the awning, the drop of its scallops and the width one scallop aims for. */
  val awningBand: Dp = 14.dp,
  val awningDrop: Dp = 20.dp,
  val awningScallop: Dp = 38.dp,
  /** The white lip along the top of a counter, between its rules. */
  val counterLip: Dp = 9.dp,
  /** A receipt: its widest, one tooth of its zigzag foot, and its barcode. */
  val receiptMax: Dp = 320.dp,
  val receiptTooth: DpSize = DpSize(24.dp, 12.dp),
  val barcode: DpSize = DpSize(180.dp, 34.dp),
  /** The shop's carpet: the baseboard over it, the least it is tall and one repeat of its pattern. */
  val baseboard: Dp = 10.dp,
  val carpetMin: Dp = 140.dp,
  val carpetRepeat: DpSize = DpSize(78.dp, 64.dp),
)

internal val DefaultSizes = Sizes()

private val LargeDialogMaxWidth = 440.dp

/** The sizes for a window of this class: a large window has room for a wider dialog. */
internal fun Sizes.forWindow(window: WindowClass): Sizes =
  if (window.large) copy(dialogMaxWidth = LargeDialogMaxWidth) else this

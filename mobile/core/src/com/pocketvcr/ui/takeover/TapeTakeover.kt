package com.pocketvcr.ui.takeover

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.designsystem.theme.wash
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.LocalStacked
import com.pocketvcr.ui.hardware.cassette.Cassette
import com.pocketvcr.ui.hardware.cassette.CassetteReels
import com.pocketvcr.ui.hardware.deck.DeckKeys
import com.pocketvcr.ui.hardware.deck.DeckTape
import com.pocketvcr.ui.hardware.deck.VcrDeck
import com.pocketvcr.ui.hardware.deck.deckCarriageRise
import com.pocketvcr.ui.hardware.deck.deckFixedHeight
import com.pocketvcr.ui.hardware.deck.deckWellInset
import com.pocketvcr.ui.sequence.OverlayFrame
import com.pocketvcr.ui.sequence.fixedSize
import com.pocketvcr.ui.sequence.fixedWidth
import com.pocketvcr.ui.sleeve.OpenTray
import com.pocketvcr.ui.sleeve.OriginKind
import com.pocketvcr.ui.sleeve.PrintedSleeve
import com.pocketvcr.ui.sleeve.SleeveLayout
import com.pocketvcr.ui.sleeve.SleeveOrigin
import com.pocketvcr.ui.sleeve.SleevePrint
import com.pocketvcr.ui.sleeve.SwingingLid
import com.pocketvcr.ui.sleeve.rememberSleeveMeasures
import org.jetbrains.compose.resources.stringResource

/**
 * Draws above the real player layout, so the last frame of the sequence is the player itself. It holds no state: the
 * host feeds it [stage] and [progress], and removes it when the run ends ([TakeoverStage.following] is null at full
 * progress) or on [onSkip], which every tap calls. Give it the size of the screen with a modifier.
 *
 * [origin] and [deckBounds] are in root coordinates. [progress] and [deckBounds] are read only while drawing and
 * laying out, so a deck that moves does not recompose the overlay or its host. Without [origin], or with reduced
 * motion, no sleeve is drawn and the cassette comes up from below the screen.
 *
 * [wound] runs from 0 to 1 while Seating waits for a copy or a download, so the supply reel fills with the wait. The
 * overlay draws its own deck over the real one from [deckStatus] and [deckKeys], and its keys cannot be pressed. In
 * Threading the overlay only clears: the television that drops in is the player's own.
 */
@Composable
internal fun TapeTakeover(
  stage: TakeoverStage,
  progress: () -> Float,
  tape: TakeoverTape,
  origin: SleeveOrigin?,
  deckBounds: () -> Rect?,
  reducedMotion: Boolean,
  onSkip: () -> Unit,
  modifier: Modifier = Modifier,
  wound: (() -> Float)? = null,
  deckStatus: String? = null,
  deckKeys: DeckKeys? = null,
) {
  val frame = remember { mutableStateOf(OverlayFrame(Size.Zero, Offset.Zero)) }
  val metrics = rememberDeckMetrics(keyed = deckKeys != null)
  var placeInDeck by remember { mutableStateOf<Rect?>(null) }
  val cover = LocalHardwareSet.current.deck.cover
  val carriageRise = with(LocalDensity.current) { deckCarriageRise().toPx() }
  val choreography by
    remember(deckBounds, origin, reducedMotion, metrics, cover, carriageRise) {
      derivedStateOf {
        TakeoverChoreography(
          TakeoverGeometry.of(
            container = frame.value.size,
            rootOffset = frame.value.offset,
            deckBounds = deckBounds(),
            origin = origin,
            metrics = metrics,
            placeInDeck = placeInDeck,
          ),
          reducedMotion,
          cover,
          carriageRise,
        )
      }
    }
  val currentOnSkip by rememberUpdatedState(onSkip)
  val seated by remember(stage, progress) { derivedStateOf { choreography.cassette(stage, progress()).seated } }
  val sleeveCovers by remember(stage, progress) { derivedStateOf { choreography.sleeve(stage, progress())?.covers } }
  val caseCovers by remember(stage, progress) { derivedStateOf { choreography.case(stage, progress())?.covers } }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .onGloballyPositioned { frame.value = OverlayFrame(it.size.toSize(), it.positionInRoot()) }
        .pointerInput(Unit) { detectTapGestures { currentOnSkip() } },
  ) {
    if (stage.forward == TakeoverStage.Seating) {
      Box(Modifier.fillMaxSize().background(Ground.Paper.colors.ground))
    }
    Box(
      Modifier
        .fillMaxSize()
        .graphicsLayer { alpha = choreography.washAlpha(stage, progress()) }
        .background(tape.sleeveColor.wash),
    )
    TakeoverDeck(stage, progress, tape, seated, deckStatus, deckKeys, { choreography }, { placeInDeck = it })
    sleeveCovers?.let { covers ->
      if (origin?.kind == OriginKind.Sleeve) TakeoverSleeve(stage, progress, origin.print, covers) { choreography }
    }
    caseCovers?.let { covers ->
      if (origin?.kind == OriginKind.Sleeve) TakeoverCase(stage, progress, origin.print, covers) { choreography }
    }
    if (!seated) {
      TakeoverCassette(stage, progress, tape, wound) { choreography }
    }
  }
}

@Composable
private fun rememberDeckMetrics(keyed: Boolean): DeckMetrics {
  val density = LocalDensity.current
  val fixedHeight = deckFixedHeight(keyed)
  val wellInset = deckWellInset()
  val sideMargin = Theme.spacing.screenSide
  val foot = Theme.sizes.deckFoot
  val wideMin = Theme.sizes.deckWideMin
  val cassetteMax = Theme.sizes.takeoverCassetteMax
  val compact = keyed && LocalStacked.current
  return remember(density, keyed, fixedHeight, wellInset, sideMargin, foot, wideMin, cassetteMax, compact) {
    with(density) {
      DeckMetrics(
        fixedHeight = fixedHeight.toPx(),
        wellInset = wellInset.toPx(),
        defaultSideMargin = sideMargin.toPx(),
        foot = foot.toPx(),
        wideMin = if (keyed) wideMin.toPx() else Float.POSITIVE_INFINITY,
        cassetteMax = cassetteMax.toPx(),
        compact = compact,
      )
    }
  }
}

@Composable
private fun TakeoverDeck(
  stage: TakeoverStage,
  progress: () -> Float,
  tape: TakeoverTape,
  seated: Boolean,
  status: String?,
  keys: DeckKeys?,
  choreography: () -> TakeoverChoreography,
  onCassetteBounds: (Rect) -> Unit,
) {
  val tapeIn by remember(stage, progress) { derivedStateOf { TakeoverMechanism.tapeIn(stage, progress()) } }
  val reels =
    remember(stage, progress) {
      CassetteReels(
        supplyTurns = { TakeoverMechanism.supplyTurns(stage, progress()) },
        takeUpTurns = { TakeoverMechanism.takeUpTurns(stage, progress()) },
      )
    }
  VcrDeck(
    readout =
      stage.readout
        ?.takeIf { tapeIn }
        ?.let { stringResource(it) }
        .orEmpty(),
    status = status.takeIf { tapeIn },
    keys = keys,
    clockUnset = !tapeIn,
    onCassetteBounds = onCassetteBounds,
    modifier =
      Modifier
        .clearAndSetSemantics {}
        .fixedSize { choreography().geometry.deck.size }
        .graphicsLayer {
          val geometry = choreography().geometry
          val frame = choreography().deck(stage, progress())
          translationX = geometry.deck.left
          translationY = geometry.deck.top + frame.offsetY
          alpha = frame.alpha
        },
    tape = if (seated) DeckTape(tape.label, tape.sleeveColor, reels = reels) else null,
    lid = { choreography().deck(stage, progress()).lid },
  )
}

@Composable
private fun TakeoverSleeve(
  stage: TakeoverStage,
  progress: () -> Float,
  print: SleevePrint,
  covers: Boolean,
  choreography: () -> TakeoverChoreography,
) {
  val picture = print.picture
  ProvideGround(Ground.Paper) {
    PrintedSleeve(
      name = print.name,
      secondLine = print.secondLine,
      duration = print.duration,
      sleeveColor = print.sleeveColor,
      style = print.style,
      stickers = print.stickers,
      blocks = print.blocks,
      secondLineDanger = print.secondLineDanger,
      durationDanger = print.durationDanger,
      modifier =
        Modifier
          .zIndex(if (covers) 1f else 0f)
          .clearAndSetSemantics {}
          .fixedSize { (choreography().geometry.sleeve?.sleeve ?: Rect.Zero).size }
          .graphicsLayer {
            val current = choreography()
            val sleeve = current.geometry.sleeve?.sleeve ?: return@graphicsLayer
            translationX = sleeve.left
            translationY = sleeve.top + (current.sleeve(stage, progress())?.offsetY ?: 0f)
          },
      thumbnail =
        if (picture != null) {
          { Image(bitmap = picture, contentDescription = null, contentScale = ContentScale.Crop) }
        } else {
          null
        },
    )
  }
}

/**
 * Draws the members' case in two layers about the cassette: the tray under it, and the lid over it while it
 * [covers] the tape.
 */
@Composable
private fun TakeoverCase(
  stage: TakeoverStage,
  progress: () -> Float,
  print: SleevePrint,
  covers: Boolean,
  choreography: () -> TakeoverChoreography,
) {
  val placed =
    Modifier
      .clearAndSetSemantics {}
      .fixedSize { (choreography().geometry.sleeve?.sleeve ?: Rect.Zero).size }
      .graphicsLayer {
        val current = choreography()
        val case = current.geometry.sleeve?.sleeve ?: return@graphicsLayer
        translationX = case.left
        translationY = case.top + (current.case(stage, progress())?.offsetY ?: 0f)
      }
  OpenTray(placed)
  SwingingLid(
    print = print,
    angle = { choreography().case(stage, progress())?.lidAngle ?: 0f },
    modifier = placed.zIndex(if (covers) 1f else 0f),
  )
}

@Composable
private fun TakeoverCassette(
  stage: TakeoverStage,
  progress: () -> Float,
  tape: TakeoverTape,
  wound: (() -> Float)?,
  choreography: () -> TakeoverChoreography,
) {
  val reels =
    remember(stage, progress, wound) {
      val tapeWound = { wound?.invoke() ?: 1f }
      CassetteReels(
        wound = tapeWound,
        supplyTurns = {
          TakeoverMechanism.windingTurns(
            tapeWound(),
          ) + TakeoverMechanism.supplyTurns(stage, progress())
        },
        takeUpTurns = { TakeoverMechanism.takeUpTurns(stage, progress()) },
      )
    }
  Cassette(
    label = tape.label,
    sleeveColor = tape.sleeveColor,
    reels = reels,
    elevation = Theme.elevation.lg,
    shadowColor = Theme.colors.shadow,
    lift = { choreography().cassette(stage, progress()).lift },
    turned = { choreography().cassette(stage, progress()).pose.rotation },
    modifier =
      Modifier
        .fixedWidth { choreography().geometry.cassetteWidth }
        .posedAs { choreography().cassette(stage, progress()) },
  )
}

private class PreviewTapeTakeover(
  val stage: TakeoverStage,
  val progress: Float,
  val reducedMotion: Boolean = false,
  val fromSleeve: Boolean = false,
  val case: TapeCase = TapeCase.Sleeve,
)

private class TapeTakeoverProvider : PreviewParameterProvider<PreviewTapeTakeover> {
  override val values =
    sequenceOf(
      PreviewTapeTakeover(TakeoverStage.Seating, progress = 0.3f),
      PreviewTapeTakeover(TakeoverStage.Seating, progress = 0.8f),
      PreviewTapeTakeover(TakeoverStage.Seating, progress = 0f, fromSleeve = true),
      PreviewTapeTakeover(TakeoverStage.Seating, progress = 0.1f, fromSleeve = true),
      PreviewTapeTakeover(TakeoverStage.Seating, progress = 0.22f, fromSleeve = true),
      PreviewTapeTakeover(TakeoverStage.Unseating, progress = 0.95f, fromSleeve = true),
      PreviewTapeTakeover(TakeoverStage.Seating, progress = 0.04f, fromSleeve = true, case = TapeCase.Clamshell),
      PreviewTapeTakeover(TakeoverStage.Seating, progress = 0.25f, fromSleeve = true, case = TapeCase.Clamshell),
      PreviewTapeTakeover(TakeoverStage.Threading, progress = 0.5f),
      PreviewTapeTakeover(TakeoverStage.Unthreading, progress = 0.5f),
      PreviewTapeTakeover(TakeoverStage.Unseating, progress = 0.5f),
      PreviewTapeTakeover(TakeoverStage.Seating, progress = 0.5f, reducedMotion = true),
    )
}

@Composable
private fun TapeTakeoverSample(takeover: PreviewTapeTakeover) {
  val measures = rememberSleeveMeasures()
  val cell = with(LocalDensity.current) { Offset(Theme.spacing.screenSide.toPx(), Theme.sizes.remoteWidth.toPx()) }
  val print =
    SleevePrint("Summer 1994", "Jul 16, 1994", "12 min", SleeveColor.Teal, picture = null, case = takeover.case)
  TapeTakeover(
    stage = takeover.stage,
    progress = { takeover.progress },
    tape = TakeoverTape(label = "Summer 1994", sleeveColor = SleeveColor.Teal),
    origin = if (takeover.fromSleeve) SleeveLayout.of(cell.y / 2f, measures).origin(cell, print) else null,
    deckBounds = { null },
    reducedMotion = takeover.reducedMotion,
    onSkip = {},
    deckStatus = takeover.stage.readout?.let { stringResource(it) },
    deckKeys = DeckKeys(onCommand = {}, onEject = {}, enabled = false),
  )
}

@WindowPreviews
@Composable
private fun TapeTakeoverPreview(
  @PreviewParameter(TapeTakeoverProvider::class) takeover: PreviewTapeTakeover,
) {
  PreviewTheme { TapeTakeoverSample(takeover) }
}

@LargeTextPreview
@Composable
private fun TapeTakeoverLargeTextPreview() {
  PreviewTheme { TapeTakeoverSample(PreviewTapeTakeover(TakeoverStage.Seating, progress = 0.8f)) }
}

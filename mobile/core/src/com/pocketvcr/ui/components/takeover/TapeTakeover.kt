package com.pocketvcr.ui.components.takeover

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import com.pocketvcr.ui.components.Cassette
import com.pocketvcr.ui.components.CassetteReels
import com.pocketvcr.ui.components.Deck
import com.pocketvcr.ui.components.DeckKeys
import com.pocketvcr.ui.components.DeckTape
import com.pocketvcr.ui.components.LocalHardwareSet
import com.pocketvcr.ui.components.LocalStacked
import com.pocketvcr.ui.components.OriginKind
import com.pocketvcr.ui.components.PrintedSleeve
import com.pocketvcr.ui.components.SleeveLayout
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.components.SleevePrint
import com.pocketvcr.ui.components.deckCarriageRise
import com.pocketvcr.ui.components.deckFixedHeight
import com.pocketvcr.ui.components.deckWellInset
import com.pocketvcr.ui.components.rememberSleeveMeasures
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors
import com.pocketvcr.ui.theme.wash
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Immutable
private data class OverlayFrame(
  val size: Size,
  val offset: Offset,
)

/**
 * The tape insert takeover and its eject, drawn full screen above the real
 * player layout so that the last frame of the sequence is the player itself. It holds no
 * state: the host feeds it the [stage] and how far through that stage the deck is, and removes it
 * when the run ends ([TakeoverStage.following] is null at full progress) or when [onSkip] is called.
 *
 * [progress] runs from 0 to 1 within [stage] and is read only while drawing and laying out.
 * [origin] is the sleeve the tape was taken from on the shelf and [deckBounds] the real deck's
 * bounds, both in root coordinates. [deckBounds] is read only while drawing and laying out, so a
 * deck that moves does not recompose the overlay or its host. Taps call [onSkip]. Give it the size
 * of the screen with a modifier.
 *
 * With an [origin] the overlay draws a copy of that sleeve where the shelf had it, and the first
 * part of Seating pulls the cassette out of it before the sleeve drops away. The eject puts
 * the cassette back the same way. Reduced motion draws no sleeve. Without one the cassette comes
 * up from below the screen.
 *
 * [wound] is how much of the tape is in the cassette while Seating waits for a copy to be made or
 * a download to finish, from 0 to 1, so the supply reel fills with that wait.
 *
 * The overlay draws its own deck over the real one, so it is given what the real one shows:
 * [deckStatus] and [deckKeys]. Its keys cannot be pressed, because the overlay takes every tap.
 * The cassette lands in the well of that deck, where the deck itself measured its place. In step 3
 * the overlay only clears: the television that drops in is the player's own.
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
  val tapeIn by remember(stage, progress) { derivedStateOf { Mechanism.tapeIn(stage, progress()) } }
  val reels =
    remember(stage, progress) {
      CassetteReels(
        supplyTurns = { Mechanism.supplyTurns(stage, progress()) },
        takeUpTurns = { Mechanism.takeUpTurns(stage, progress()) },
      )
    }
  Deck(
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
        .layout { measurable, _ ->
          val deck = choreography().geometry.deck
          val placeable =
            measurable.measure(Constraints.fixed(deck.width.roundToInt(), deck.height.roundToInt()))
          layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }.graphicsLayer {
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

/**
 * The copy of the sleeve on the shelf. It is in the shelf's colours whatever ground the player is
 * on, and is over the cassette only while it [covers] part of it.
 */
@Composable
private fun TakeoverSleeve(
  stage: TakeoverStage,
  progress: () -> Float,
  print: SleevePrint,
  covers: Boolean,
  choreography: () -> TakeoverChoreography,
) {
  val picture = print.picture
  CompositionLocalProvider(LocalColors provides Ground.Paper.colors) {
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
          .layout { measurable, _ ->
            val sleeve = choreography().geometry.sleeve?.sleeve ?: Rect.Zero
            val placeable =
              measurable.measure(Constraints.fixed(sleeve.width.roundToInt(), sleeve.height.roundToInt()))
            layout(placeable.width, placeable.height) { placeable.place(IntOffset.Zero) }
          }.graphicsLayer {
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
        supplyTurns = { Mechanism.windingTurns(tapeWound()) + Mechanism.supplyTurns(stage, progress()) },
        takeUpTurns = { Mechanism.takeUpTurns(stage, progress()) },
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
        .layout { measurable, _ ->
          val width = choreography().geometry.cassetteWidth.roundToInt()
          val placeable = measurable.measure(Constraints(minWidth = width, maxWidth = width))
          layout(placeable.width, placeable.height) { placeable.place(IntOffset.Zero) }
        }.graphicsLayer {
          val cassette = choreography().cassette(stage, progress())
          translationX = cassette.pose.center.x - size.width / 2f
          translationY = cassette.pose.center.y - size.height / 2f
          scaleX = cassette.pose.scale
          scaleY = cassette.pose.scale
          rotationZ = cassette.pose.rotation
          alpha = cassette.alpha
        },
  )
}

private class PreviewTakeover(
  val stage: TakeoverStage,
  val progress: Float,
  val reducedMotion: Boolean = false,
  val fromSleeve: Boolean = false,
)

private class TakeoverProvider : PreviewParameterProvider<PreviewTakeover> {
  override val values =
    sequenceOf(
      PreviewTakeover(TakeoverStage.Seating, progress = 0.3f),
      PreviewTakeover(TakeoverStage.Seating, progress = 0.8f),
      PreviewTakeover(TakeoverStage.Seating, progress = 0f, fromSleeve = true),
      PreviewTakeover(TakeoverStage.Seating, progress = 0.1f, fromSleeve = true),
      PreviewTakeover(TakeoverStage.Seating, progress = 0.22f, fromSleeve = true),
      PreviewTakeover(TakeoverStage.Unseating, progress = 0.95f, fromSleeve = true),
      PreviewTakeover(TakeoverStage.Threading, progress = 0.5f),
      PreviewTakeover(TakeoverStage.Unthreading, progress = 0.5f),
      PreviewTakeover(TakeoverStage.Unseating, progress = 0.5f),
      PreviewTakeover(TakeoverStage.Seating, progress = 0.5f, reducedMotion = true),
    )
}

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun TapeTakeoverPreview(
  @PreviewParameter(TakeoverProvider::class) takeover: PreviewTakeover,
) {
  Theme {
    val measures = rememberSleeveMeasures()
    val cell = with(LocalDensity.current) { Offset(Theme.spacing.screenSide.toPx(), Theme.sizes.remoteWidth.toPx()) }
    val print = SleevePrint("Summer 1994", "Jul 16, 1994", "12 min", SleeveColor.Teal, picture = null)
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
}

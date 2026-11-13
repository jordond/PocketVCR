package app.bekindrewind.ui.components.takeover

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.toSize
import app.bekindrewind.ui.components.Cassette
import app.bekindrewind.ui.components.Deck
import app.bekindrewind.ui.components.DeckKeys
import app.bekindrewind.ui.components.DeckTape
import app.bekindrewind.ui.components.deckRestHeight
import app.bekindrewind.ui.theme.Ground
import app.bekindrewind.ui.theme.Theme
import app.bekindrewind.ui.theme.colors
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val CameraDistanceFactor = 12f

@Immutable
private data class OverlayFrame(
  val size: Size,
  val offset: Offset,
)

/**
 * The tape insert takeover and its eject, drawn full screen above the real player
 * layout so that the last frame of the sequence is the player itself. It holds no state:
 * the host feeds it the [stage] and how far through that stage the deck is, and removes it when
 * the run ends ([TakeoverStage.following] is null at full progress) or when [onSkip] is called.
 *
 * [progress] runs from 0 to 1 within [stage] and is read only while drawing and laying out.
 * [origin] is the sleeve's bounds on the shelf and [deckBounds] the real deck's bounds, both in
 * root coordinates. Set [afterConversion] to false when the run starts at [TakeoverStage.Seating]
 * for a tape that already exists. Taps call [onSkip] in every stage but [TakeoverStage.Converting].
 * Give it the size of the screen with a modifier.
 *
 * The overlay draws its own deck over the real one, so it is given what the real one shows:
 * [deckStatus] and [deckKeys]. Its keys cannot be pressed, because the overlay takes every tap.
 * The cassette lands in the slot of that deck, where the deck itself measured it.
 */
@Composable
internal fun TapeTakeover(
  stage: TakeoverStage,
  progress: () -> Float,
  tape: TakeoverTape,
  origin: Rect?,
  deckBounds: Rect?,
  reducedMotion: Boolean,
  onSkip: () -> Unit,
  modifier: Modifier = Modifier,
  afterConversion: Boolean = true,
  deckStatus: String? = null,
  deckKeys: DeckKeys? = null,
) {
  val frame = remember { mutableStateOf(OverlayFrame(Size.Zero, Offset.Zero)) }
  val metrics = rememberDeckMetrics(keyed = deckKeys != null)
  var slotInDeck by remember { mutableStateOf<Rect?>(null) }
  val choreography by
    remember(deckBounds, origin, afterConversion, reducedMotion, metrics) {
      derivedStateOf {
        TakeoverChoreography(
          TakeoverGeometry.of(
            container = frame.value.size,
            rootOffset = frame.value.offset,
            deckBounds = deckBounds,
            origin = origin,
            afterConversion = afterConversion,
            metrics = metrics,
            slotInDeck = slotInDeck,
          ),
          reducedMotion,
        )
      }
    }
  val currentOnSkip by rememberUpdatedState(onSkip)
  val colors = Ground.Takeover.colors

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .onGloballyPositioned { frame.value = OverlayFrame(it.size.toSize(), it.positionInRoot()) }
        .pointerInput(stage) {
          detectTapGestures { if (stage != TakeoverStage.Converting) currentOnSkip() }
        },
  ) {
    if (stage.forward == TakeoverStage.Seating && (stage.reversed || !afterConversion)) {
      Box(Modifier.fillMaxSize().background(Ground.Paper.colors.ground))
    }
    if (afterConversion && (stage == TakeoverStage.Converting || stage == TakeoverStage.Seating)) {
      Box(
        Modifier
          .fillMaxSize()
          .graphicsLayer { alpha = choreography.yellowAlpha(stage) }
          .background(colors.ground),
      )
    }
    if (stage != TakeoverStage.Converting) {
      Box(
        Modifier
          .fillMaxSize()
          .graphicsLayer {
            translationY = choreography.curtainOffset(stage, progress())
            alpha = choreography.magentaAlpha(stage, progress())
          }.background(colors.primary),
      )
      TakeoverDeck(stage, progress, tape, deckStatus, deckKeys, { choreography }, { slotInDeck = it })
    }
    if (stage != TakeoverStage.Threading && stage != TakeoverStage.Unthreading) {
      TakeoverCassette(stage, progress, tape, { choreography })
    }
    if (stage == TakeoverStage.Converting || stage == TakeoverStage.Seating) {
      TakeoverDecor(stage, progress, tape, { choreography })
    }
  }
}

@Composable
private fun rememberDeckMetrics(keyed: Boolean): DeckMetrics {
  val density = LocalDensity.current
  val height = deckRestHeight(keyed)
  val sideMargin = Theme.spacing.screenSide
  return remember(density, height, sideMargin) {
    with(density) { DeckMetrics(defaultHeight = height.toPx(), defaultSideMargin = sideMargin.toPx()) }
  }
}

@Composable
private fun TakeoverDeck(
  stage: TakeoverStage,
  progress: () -> Float,
  tape: TakeoverTape,
  status: String?,
  keys: DeckKeys?,
  choreography: () -> TakeoverChoreography,
  onSlotBounds: (Rect) -> Unit,
) {
  val seated = stage == TakeoverStage.Threading || stage == TakeoverStage.Unthreading
  Deck(
    readout = stage.readout?.let { stringResource(it) }.orEmpty(),
    status = status,
    keys = keys,
    onSlotBounds = onSlotBounds,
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
    tape = if (seated) DeckTape(tape.label, tape.sleeveColor) else null,
    flap = { choreography().deck(stage, progress()).flap },
  )
}

@Composable
private fun TakeoverCassette(
  stage: TakeoverStage,
  progress: () -> Float,
  tape: TakeoverTape,
  choreography: () -> TakeoverChoreography,
) {
  Box(
    Modifier.fillMaxSize().drawWithContent {
      val clipBottom = choreography().cassette(stage, progress()).clipBottom
      if (clipBottom == null) {
        drawContent()
      } else {
        clipRect(bottom = clipBottom) { this@drawWithContent.drawContent() }
      }
    },
  ) {
    Cassette(
      label = tape.label,
      sleeveColor = tape.sleeveColor,
      nameReveal = { choreography().nameReveal(stage, progress()) },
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
            rotationX = cassette.pose.tiltDegrees
            cameraDistance = CameraDistanceFactor * density
            alpha = cassette.alpha
          },
    )
  }
}

@Composable
private fun TakeoverDecor(
  stage: TakeoverStage,
  progress: () -> Float,
  tape: TakeoverTape,
  choreography: () -> TakeoverChoreography,
) {
  val colors = Ground.Takeover.colors
  val fills = remember(colors) { listOf(colors.primary, colors.secondary) }
  val picture = tape.picture
  val outlineWidth = Theme.borders.thin
  Spacer(
    Modifier.fillMaxSize().drawBehind {
      val current = choreography()
      val width = outlineWidth.toPx()
      if (picture != null && stage == TakeoverStage.Converting) {
        drawPicture(picture, current.picture(stage, progress()), colors.outline, width)
      }
      drawStars(current, stage, progress(), fills, colors.outline, width)
    },
  )
}

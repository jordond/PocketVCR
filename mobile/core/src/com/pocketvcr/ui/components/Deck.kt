package com.pocketvcr.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_eject
import com.pocketvcr.resources.deck_clock_unset
import com.pocketvcr.resources.deck_description
import com.pocketvcr.resources.deck_well_empty
import com.pocketvcr.resources.hardware_brand
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.ktx.rememberLoopPhase
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.offsetShadow
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration

private const val WidestReadout = "0:00:00"
private const val WidestTimecode = "00:00:00:00"
private const val WindKeyWeight = 50f
private const val PlayKeyWeight = 74f
private const val EjectKeyWeight = 44f

/** The well as drawn: 326 by 181, holding a cassette 300 wide at (13, 8). */
private const val WellAspect = 326f / 181f
private const val CassetteInWell = 300f / 326f
private const val CassetteLeftInWell = 13f / 326f
private const val CassetteTopInWell = 8f / 181f
private const val SpindleRadius = 10f / 300f
private const val SpindleCoreRadius = 4f / 300f
private const val FootInset = 26f / 350f
private const val EarShare = 0.6f
private const val CarriageEdge = 2.5f
private val CarriageClunk = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)
private const val FlapEdge = 4f
private const val ShutterEdge = 3f
private const val DoorFrame = 3f
private const val LatchWidth = 2.5f
private const val LatchHeight = 30f / 182f
private const val CameraControlHeight = 14f / 6f
private const val ZoomRockerWidth = 44f / 14f
private const val MeterWidth = 14f
private const val MeterGap = 0.2f
private const val MeterOffset = 0.37f
private const val MeterRipple = 3f
private const val MeterRest = 0.55f
private const val MeterSwing = 0.25f
private const val MeterJitter = 0.15f
private const val DrumCount = 4

/** The share of its width that the well of a wide deck takes, with the display and the keys beside it. */
private const val WideWellShare = 0.46f

/** The share of its width that the well of a compact deck takes, with the display beside it and the keys under both. */
private const val CompactWellShare = 0.56f

/** The lid's two glints: the centre and the width of each, in shares of the well's width. */
private val LidGlints = listOf(77f / 326f to 34f / 326f, 110.5f / 326f to 9f / 326f)
private const val LidGlintCenterY = 100f / 181f
private val LidGlintReach = Offset(75f / 326f, -141f / 326f)

@Immutable
data class DeckTape(
  val label: String,
  val sleeveColor: SleeveColor,
  val played: () -> Float = { 0f },
  val runtime: Duration = TapeReels.StandardRuntime,
  val reels: CassetteReels = CassetteReels.Resting,
)

/**
 * The working keys of a deck: rewind, play and pause, fast forward and eject, in one row
 * beside the display.
 *
 * [active] is the key of the mode the deck is in, which stays down with its light on. [pending] is
 * a key the deck has not accepted yet, which stays down unlit. [playing] turns the play key into
 * pause, and an active play key that is not [playing] is paused, so its light blinks.
 *
 * [onCommand] reports a tap. [onHold] reports the start and the end of a long press on a
 * [TransportButton.holdable] key, and a press that became a hold does not also report a tap.
 */
@Immutable
data class DeckKeys(
  val onCommand: (TransportButton) -> Unit,
  val onEject: () -> Unit,
  val active: TransportButton? = null,
  val pending: TransportButton? = null,
  val playing: Boolean = false,
  val enabled: Boolean = true,
  val onHold: (button: TransportButton, held: Boolean) -> Unit = { _, _ -> },
)

/**
 * The front panel of the VCR: a well under a smoked glass lid, in which the loaded cassette
 * lies face up with its reels turning, and under it one row with the display and, with [keys], the
 * deck's own working keys. Without them nothing on it can be pressed.
 *
 * [tape] is the cassette in the well. [lid] is how far the lid has swung shut from its rear edge,
 * from 0 (open) to 1 (shut), and is read while drawing so the insert sequence can animate it
 * without recomposing.
 *
 * A deck with keys that is given at least `sizes.deckWideMin` lays itself out wide: the well
 * at the left, and beside it the display over one row of keys. It decides that from its own width,
 * so the takeover's copy of a deck is arranged as the deck it covers.
 *
 * A narrower deck with keys under a television that stands on it ([LocalStacked]) is compact: the
 * well takes part of its width with the display beside it, and the keys are in a row of their own
 * under both. It is much the shorter for it, and the height goes to the picture.
 *
 * [readout] is read by the counter alone, so a deck that counts writes only its counter again.
 * [status] is the line a deck with keys writes above its [readout]: the mode and the tape speed.
 * [clockUnset] is a deck with nothing in it and nothing to count, which shows the clock nobody set.
 * [list] makes the display a button that opens the list of what is on the tape, with a tab that says which video plays.
 * [onCassetteBounds] is told where a cassette lies in the well, inside the deck's own bounds, for
 * the takeover, which lands the cassette there.
 */
@Composable
fun Deck(
  readout: () -> String,
  modifier: Modifier = Modifier,
  tape: DeckTape? = null,
  lid: () -> Float = { 0f },
  elevation: Dp = Theme.elevation.none,
  status: String? = null,
  keys: DeckKeys? = null,
  list: DeckList? = null,
  clockUnset: Boolean = false,
  onCassetteBounds: ((Rect) -> Unit)? = null,
) {
  val set = LocalHardwareSet.current
  val skin = set.deck
  // The bottom half of one box: square where the television stands on it, over the television's shadow.
  val joined = set.joined && LocalStacked.current
  // Under a television that stands on it the deck is compact, so the picture has the height.
  val compact = keys != null && LocalStacked.current
  val shape = (skin.shape ?: Theme.shapes.sm).let { if (joined) it.squared(top = true) else it }
  val outline = Theme.colors.shadow
  val shadow = if (joined) set.television.shadow ?: Theme.colors.primary else outline
  val description = stringResource(Res.string.deck_description)
  val placed = remember { CassettePlacement() }
  val reportCassette by rememberUpdatedState(onCassetteBounds)
  val report = { placed.bounds()?.let { reportCassette?.invoke(it) } }
  val foot = Theme.sizes.deckFoot
  val footWidth = Theme.sizes.deckFootWidth
  val inset = deckWellInset()
  val bevel = Theme.borders.thin
  val wideMin = Theme.sizes.deckWideMin
  val gap = Theme.spacing.xs
  val played = tape?.played
  val runtime = tape?.runtime
  // Read by a counter that shows frames, and by nothing else.
  val frame =
    remember(played, runtime) {
      {
        if (played != null &&
          runtime != null
        ) {
          timecodeFrame(played(), runtime)
        } else {
          0
        }
      }
    }

  BoxWithConstraints(
    modifier =
      modifier
        .padding(bottom = foot)
        .onGloballyPositioned {
          placed.deck = it
          report()
        }.offsetShadow(elevation, shape, shadow)
        .drawBehind { if (skin.feet) drawFeet(foot.toPx(), footWidth.toPx(), skin.footColor) }
        .background(skin.face, shape)
        .drawBehind { skin.cheeks?.let { drawCheeks(it, inset.toPx() * EarShare, shape, outline, bevel.toPx()) } }
        .border(Theme.borders.regular, outline, shape)
        .drawBehind {
          drawLine(
            color = skin.bevel,
            start = Offset(inset.toPx(), inset.toPx() / 2),
            end = Offset(size.width - inset.toPx(), inset.toPx() / 2),
            strokeWidth = bevel.toPx() / 2,
            cap = StrokeCap.Round,
          )
          if (skin.ears) drawEars(inset.toPx() * EarShare, outline, bevel.toPx())
        }.padding(inset)
        .semantics { contentDescription = description },
  ) {
    val playing = keys?.active == TransportButton.PlayPause && keys.playing
    val show =
      DisplayShow(
        unset = clockUnset && skin.counter == CounterStyle.Digits,
        tapeIn = tape != null,
        run = tapeRun(keys),
      )
    val well: @Composable (Modifier) -> Unit = { wellModifier ->
      Well(
        tape = tape,
        lid = lid,
        skin = skin,
        onCassettePlaced = {
          placed.cassette = it
          report()
        },
        modifier = wellModifier,
      )
    }
    if (keys != null && maxWidth + inset * 2 >= wideMin) {
      val wellWidth = maxWidth * WideWellShare
      // The order follows the tape, which runs left to right in every language.
      CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Ltr,
        LocalKeySkin provides skin.keys,
      ) {
        Row(
          modifier = Modifier.height(wellWidth / WellAspect),
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        ) {
          well(Modifier.width(wellWidth).fillMaxHeight())
          Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
            Display(
              readout = readout,
              status = status.orEmpty(),
              skin = skin,
              frame = frame,
              show = show,
              modifier = Modifier.weight(1f).fillMaxWidth(),
              list = list,
              large = true,
            )
            Row(
              modifier = Modifier.height(Theme.sizes.deckKeyRow + Theme.elevation.sm),
              horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
              Keys(keys, skin)
            }
            BrandStrip(lit = tape != null, playing = playing, skin = skin)
          }
        }
      }
    } else if (keys != null && compact) {
      val wellWidth = maxWidth * CompactWellShare
      CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Ltr,
        LocalKeySkin provides skin.keys,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
          // As tall as the well, and taller only where large text makes the display so.
          Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(gap),
          ) {
            well(Modifier.width(wellWidth).aspectRatio(WellAspect))
            Display(
              readout = readout,
              status = status.orEmpty(),
              skin = skin,
              frame = frame,
              show = show,
              modifier = Modifier.weight(1f).fillMaxHeight(),
              list = list,
              large = true,
              largeCounter = false,
            )
          }
          Row(
            modifier = Modifier.height(Theme.sizes.deckKeyRow + Theme.elevation.sm),
            horizontalArrangement = Arrangement.spacedBy(gap),
          ) {
            Keys(keys, skin)
          }
          BrandStrip(lit = tape != null, playing = playing, skin = skin)
        }
      }
    } else {
      Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        well(Modifier.fillMaxWidth().aspectRatio(WellAspect))
        CompositionLocalProvider(
          LocalLayoutDirection provides LayoutDirection.Ltr,
          LocalKeySkin provides skin.keys,
        ) {
          if (keys == null) {
            Row { Display(readout, skin, frame, show) }
          } else {
            KeyRow(readout, status.orEmpty(), keys, skin, list, frame, show)
          }
        }
        BrandStrip(lit = tape != null, playing = playing, skin = skin)
      }
    }
  }
}

/** A [Deck] whose [readout] does not count, given as it is. */
@Composable
fun Deck(
  readout: String,
  modifier: Modifier = Modifier,
  tape: DeckTape? = null,
  lid: () -> Float = { 0f },
  elevation: Dp = Theme.elevation.none,
  status: String? = null,
  keys: DeckKeys? = null,
  list: DeckList? = null,
  clockUnset: Boolean = false,
  onCassetteBounds: ((Rect) -> Unit)? = null,
) {
  val current by rememberUpdatedState(readout)
  val counted: () -> String = remember { { current } }
  Deck(
    readout = counted,
    modifier = modifier,
    tape = tape,
    lid = lid,
    elevation = elevation,
    status = status,
    keys = keys,
    list = list,
    clockUnset = clockUnset,
    onCassetteBounds = onCassetteBounds,
  )
}

@Composable
private fun KeyRow(
  readout: () -> String,
  status: String,
  keys: DeckKeys,
  skin: DeckSkin,
  list: DeckList?,
  frame: () -> Int,
  show: DisplayShow,
) {
  // The row grows when text is large, and not otherwise.
  Row(
    modifier = Modifier.heightIn(min = Theme.sizes.deckKeyRow + Theme.elevation.sm).height(IntrinsicSize.Min),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    Display(readout, status, skin, frame, show, Modifier.fillMaxHeight().padding(bottom = Theme.elevation.sm), list)
    Keys(keys, skin)
  }
}

@Composable
private fun RowScope.Keys(
  keys: DeckKeys,
  skin: DeckSkin,
) {
  if (skin.jogWheel) {
    DeckKey(
      button = TransportButton.PlayPause,
      keys = keys,
      skin = skin.playKeys,
      modifier = Modifier.weight(PlayKeyWeight).fillMaxHeight(),
    )
    JogWheel(keys, skin, Modifier.weight(WindKeyWeight * 2).fillMaxHeight())
  } else {
    WindAndPlayKeys(keys, skin)
  }
  HardwareKey(
    icon = Icons.Eject,
    contentDescription = stringResource(Res.string.action_eject),
    onClick = keys.onEject,
    modifier = Modifier.weight(EjectKeyWeight).fillMaxHeight(),
  )
}

@Composable
private fun RowScope.WindAndPlayKeys(
  keys: DeckKeys,
  skin: DeckSkin,
) {
  TransportButton.entries.forEach { button ->
    DeckKey(
      button = button,
      keys = keys,
      skin = if (button == TransportButton.PlayPause) skin.playKeys else skin.keys,
      modifier =
        Modifier
          .weight(if (button == TransportButton.PlayPause) PlayKeyWeight else WindKeyWeight)
          .fillMaxHeight(),
    )
  }
}

/** The widest a deck in its tall arrangement can be and still be no taller than [height]. */
@Composable
internal fun deckWidthForHeight(
  height: Dp,
  keyed: Boolean,
): Dp = ((height - deckFixedHeight(keyed)) * WellAspect + deckWellInset() * 2).coerceAtLeast(0.dp)

/** The part of a deck's height that does not grow with its width: everything but the well. */
@Composable
internal fun deckFixedHeight(keyed: Boolean): Dp {
  val density = LocalDensity.current
  val row =
    if (keyed) {
      Theme.sizes.deckKeyRow + Theme.elevation.sm
    } else {
      with(density) {
        Theme.typography.readout.lineHeight
          .toDp()
      } + Theme.spacing.xxs * 2
    }
  val brand =
    with(density) {
      Theme.typography.caption.lineHeight
        .toDp()
    }
  return deckWellInset() * 2 + Theme.spacing.xs * 2 + row + brand + Theme.sizes.deckFoot
}

/** How far the well is from the deck's sides. */
@Composable
internal fun deckWellInset(): Dp = Theme.borders.regular + Theme.spacing.xs

/**
 * The height of a deck of [width], given its [fixedHeight] and how far its well is from its sides,
 * in pixels. A deck of [wideMin] or more is wide: it is as tall as its well, which is beside
 * its display and keys, and its [foot]. A narrower one that is [compact] has a well that takes only
 * part of its width.
 */
internal fun deckHeightFor(
  width: Float,
  fixedHeight: Float,
  wellInset: Float,
  foot: Float = 0f,
  wideMin: Float = Float.POSITIVE_INFINITY,
  compact: Boolean = false,
): Float {
  val well = wellWidth(width, wellInset, wideMin, compact)
  return if (width >= wideMin) 2f * wellInset + foot + well / WellAspect else fixedHeight + well / WellAspect
}

private fun wellWidth(
  width: Float,
  wellInset: Float,
  wideMin: Float,
  compact: Boolean,
): Float =
  (width - 2f * wellInset).coerceAtLeast(0f) *
    when {
      width >= wideMin -> WideWellShare
      compact -> CompactWellShare
      else -> 1f
    }

/**
 * Where a cassette lies inside a deck of [width] whose well is [wellInset] from its sides, in
 * pixels. The well of a deck of [wideMin] or more takes only part of its width.
 */
internal fun cassettePlaceInDeck(
  width: Float,
  wellInset: Float,
  wideMin: Float = Float.POSITIVE_INFINITY,
  compact: Boolean = false,
): Rect {
  val well = wellWidth(width, wellInset, wideMin, compact)
  val cassette = well * CassetteInWell
  return Rect(
    offset = Offset(wellInset + well * CassetteLeftInWell, wellInset + well / WellAspect * CassetteTopInWell),
    size = Size(cassette, cassette / CassetteView.Top.aspectRatio),
  )
}

private class CassettePlacement {
  var deck: LayoutCoordinates? = null
  var cassette: LayoutCoordinates? = null

  fun bounds(): Rect? {
    val deck = deck?.takeIf { it.isAttached } ?: return null
    val cassette = cassette?.takeIf { it.isAttached } ?: return null
    return deck.localBoundingBoxOf(cassette, clipBounds = false)
  }
}

/** The feet show under the panel, which is drawn over their upper half. They stand on its shadow. */
private fun DrawScope.drawFeet(
  height: Float,
  width: Float,
  color: Color,
) {
  fun foot(left: Float) =
    drawRoundRect(
      color = color,
      topLeft = Offset(left, size.height - height),
      size = Size(width, height * 2),
      cornerRadius = CornerRadius(height / 2),
    )
  foot(FootInset * size.width)
  foot((1f - FootInset) * size.width - width)
}

@Composable
private fun DeckKey(
  button: TransportButton,
  keys: DeckKeys,
  skin: KeySkin,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val hold = remember { HoldTracker() }
  if (button.holdable) {
    HoldEffect(interactionSource, hold) { held -> keys.onHold(button, held) }
  }
  val active = button == keys.active
  val running = active && keys.enabled

  HardwareKey(
    icon = button.icon(keys.playing),
    contentDescription = stringResource(button.label(keys.playing)),
    onClick = { if (!hold.consumeClick()) keys.onCommand(button) },
    modifier = modifier.testTag(button.testTag).semantics { selected = active },
    light =
      when {
        !active -> KeyLight.Off
        button == TransportButton.PlayPause && !keys.playing -> KeyLight.Blinking
        else -> KeyLight.On
      },
    latched = active || button == keys.pending,
    enabled = keys.enabled,
    iconModifier = if (running && button.holdable) runningIconMotion(button, keys.playing) else Modifier,
    skin = skin,
    interactionSource = interactionSource,
  )
}

/** How far up a carriage rests while its lid is open, which is where the takeover lays the cassette on it. */
@Composable
internal fun deckCarriageRise(): Dp = Theme.spacing.sm

/**
 * The well the cassette lies in. A cassette's place is laid out whether or not one is there, so
 * the takeover can be told where to land it.
 */
@Composable
private fun Well(
  tape: DeckTape?,
  lid: () -> Float,
  skin: DeckSkin,
  onCassettePlaced: (LayoutCoordinates) -> Unit,
  modifier: Modifier = Modifier,
) {
  val frame = Theme.borders.thin
  val shape = Theme.shapes.xs
  val rise = deckCarriageRise()
  val emptyDescription = stringResource(Res.string.deck_well_empty)

  Box(
    modifier =
      modifier
        .clip(shape)
        .background(HardwareColors.slot)
        .then(
          if (tape == null) {
            Modifier.semantics { contentDescription = emptyDescription }
          } else {
            Modifier
          },
        ).drawWithContent {
          val shut = lid().coerceIn(0f, 1f)
          // A carriage rests popped up and clunks down as its lid shuts, a little past its place and
          // back. Only the drawing moves, so the cassette's place is where the takeover is told it is.
          val lift = if (skin.cover == WellCover.Carriage) rise.toPx() * (1f - CarriageClunk.transform(shut)) else 0f
          translate(top = -lift) {
            this@drawWithContent.drawContent()
            drawCover(skin, shut, frame.toPx())
          }
          drawOutline(
            outline = shape.createOutline(size, layoutDirection, this),
            color = skin.wellFrame,
            style = Stroke(frame.toPx() * 2),
          )
        },
  ) {
    Box(
      Modifier
        .cassettePlace()
        .onGloballyPositioned(onCassettePlaced)
        .then(if (tape == null) Modifier.drawBehind { drawEmptyPlace(frame.toPx()) } else Modifier),
    ) {
      if (tape != null) {
        Cassette(
          label = tape.label,
          sleeveColor = tape.sleeveColor,
          played = tape.played,
          runtime = tape.runtime,
          reels = tape.reels,
          seated = true,
        )
      }
    }
  }
}

/** Places a cassette in the well: a little in from the left and from the rear edge. */
private fun Modifier.cassettePlace(): Modifier =
  layout { measurable, constraints ->
    val width = (constraints.maxWidth * CassetteInWell).roundToInt()
    val height = (width / CassetteView.Top.aspectRatio).roundToInt()
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(constraints.maxWidth, constraints.maxHeight) {
      placeable.place(
        (constraints.maxWidth * CassetteLeftInWell).roundToInt(),
        (constraints.maxHeight * CassetteTopInWell).roundToInt(),
      )
    }
  }

/** An outline where the cassette goes, and the two spindles that turn its hubs. */
private fun DrawScope.drawEmptyPlace(stroke: Float) {
  drawRoundRect(
    color = HardwareColors.shellRaised,
    cornerRadius = CornerRadius(CassetteCorner * size.width),
    style = Stroke(stroke),
  )
  CassetteHubs.toList().forEach { hub ->
    val center = Offset(hub.x * size.width, hub.y * size.height)
    drawCircle(HardwareColors.hub, SpindleRadius * size.width, center)
    drawCircle(HardwareColors.slot, SpindleCoreRadius * size.width, center)
  }
}

/** What covers the well, [shut] from 0 to 1. Each kind opens its own way, which is how the cassette goes in. */
private fun DrawScope.drawCover(
  skin: DeckSkin,
  shut: Float,
  frame: Float,
) {
  when (skin.cover) {
    WellCover.Lid -> {
      drawLid(shut, HardwareColors.lidSmoke, skin.wellFrame, frame)
    }
    WellCover.Carriage -> {
      drawLid(shut, HardwareColors.carriageSmoke, skin.wellFrame, frame * CarriageEdge)
    }
    WellCover.Flap -> {
      // A tinted window whose flap lifts from its top edge, with a solid strip along its foot.
      drawLid(shut, HardwareColors.windowTint, skin.coverPanel, frame * FlapEdge)
    }
    WellCover.Door -> {
      if (shut > 0f) {
        scale(scaleX = shut, scaleY = 1f, pivot = Offset.Zero) { drawDoor(skin.wellFrame, frame) }
      }
    }
    WellCover.Shutter -> {
      clipRect {
        translate(top = -size.height * (1f - shut)) {
          drawGlass(HardwareColors.shutterSmoke)
          drawEdge(skin.bevel, frame * ShutterEdge)
        }
      }
    }
  }
}

/** A camcorder's tape door: smoked glass in a thick frame, with a latch at its free edge. */
private fun DrawScope.drawDoor(
  frameColor: Color,
  frame: Float,
) {
  drawGlass(HardwareColors.doorSmoke)
  val border = frame * DoorFrame
  drawRect(
    frameColor,
    topLeft = Offset(border / 2, border / 2),
    size = Size(size.width - border, size.height - border),
    style = Stroke(border),
  )
  drawRect(HardwareColors.shellOutline, style = Stroke(frame))
  val latch = Size(frame * LatchWidth, size.height * LatchHeight)
  drawRoundRect(
    color = HardwareColors.shellEmboss,
    topLeft = Offset(size.width - frame - latch.width, (size.height - latch.height) / 2),
    size = latch,
    cornerRadius = CornerRadius(frame),
  )
}

/** A glass cover hinged at the rear edge, which is the top. [shut] runs from 0 to 1. */
private fun DrawScope.drawLid(
  shut: Float,
  smoke: Color,
  edge: Color,
  edgeWidth: Float,
) {
  if (shut <= 0f) return
  scale(scaleX = 1f, scaleY = shut, pivot = Offset.Zero) {
    drawGlass(smoke)
    drawEdge(edge, edgeWidth)
  }
}

/** Tinted glass with two glints across it. */
private fun DrawScope.drawGlass(smoke: Color) {
  drawRect(smoke)
  clipRect {
    LidGlints.forEach { (center, width) ->
      val middle = Offset(center * size.width, LidGlintCenterY * size.height)
      val reach = LidGlintReach * size.width
      drawLine(
        color = HardwareColors.lidGlint,
        start = middle - reach,
        end = middle + reach,
        strokeWidth = width * size.width,
      )
    }
  }
}

/** The solid strip along a cover's front edge. */
private fun DrawScope.drawEdge(
  color: Color,
  width: Float,
) {
  drawRect(color, topLeft = Offset(0f, size.height - width), size = Size(size.width, width))
}

/** A strip down each side of the face, inside its rounded corners, set off from it by a line. */
private fun DrawScope.drawCheeks(
  color: Color,
  width: Float,
  shape: Shape,
  line: Color,
  stroke: Float,
) {
  val face = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawCheeks)) }
  clipPath(face) {
    drawRect(color, size = Size(width, size.height))
    drawRect(color, topLeft = Offset(size.width - width, 0f), size = Size(width, size.height))
    listOf(width, size.width - width).forEach { x ->
      drawLine(line, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
    }
  }
}

@Composable
private fun BrandStrip(
  lit: Boolean,
  playing: Boolean,
  skin: DeckSkin,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = Res.string.hardware_brand,
      modifier = Modifier.weight(1f),
      color = skin.print,
      style = Theme.typography.caption,
      maxLines = 1,
    )
    when (skin.strip) {
      DeckStrip.Plain -> Unit
      DeckStrip.Camera -> CameraControls(skin)
      DeckStrip.Meters -> LevelMeters(playing, skin)
    }
    Spacer(
      Modifier
        .size(Theme.sizes.deckLight)
        .background(if (lit) skin.lightOn else skin.lightOff, Theme.shapes.circle),
    )
  }
}

/** A camcorder's record button and zoom rocker. They are part of the drawing and are not pressed. */
@Composable
private fun CameraControls(skin: DeckSkin) {
  val height = Theme.sizes.deckLight * CameraControlHeight
  Spacer(
    Modifier
      .size(width = height * ZoomRockerWidth, height = height)
      .background(HardwareColors.shell, Theme.shapes.pill)
      .border(Theme.borders.thin, skin.keys.outline, Theme.shapes.pill),
  )
  Spacer(
    Modifier
      .size(height)
      .background(HardwareColors.lampRed, Theme.shapes.circle)
      .border(Theme.borders.thin, skin.keys.outline, Theme.shapes.circle),
  )
}

/**
 * Two level meters, which move while the tape plays and lie at zero otherwise. They follow the
 * shared clock and not the sound, which the deck does not measure.
 */
@Composable
private fun LevelMeters(
  playing: Boolean,
  skin: DeckSkin,
) {
  val phase = rememberLoopPhase(Motion.BlinkLoop, label = "LevelMeters")
  val height = Theme.sizes.deckLight
  val pad = Theme.borders.thin
  Spacer(
    Modifier
      .size(width = height * MeterWidth, height = height * 2 + pad * 2)
      .background(skin.displayGround, Theme.shapes.xs)
      .padding(pad)
      .drawBehind {
        val gap = size.height * MeterGap
        val bar = (size.height - gap) / 2
        repeat(2) { meter ->
          val top = meter * (bar + gap)
          drawRect(HardwareColors.meterTrack, topLeft = Offset(0f, top), size = Size(size.width, bar))
          val level = if (playing) meterLevel(phase.value, meter) else 0f
          drawRect(skin.lightOn, topLeft = Offset(0f, top), size = Size(size.width * level, bar))
        }
      },
  )
}

/** How full a meter is at [phase] of the loop, from 0 to 1. The two meters are out of step. */
private fun meterLevel(
  phase: Float,
  meter: Int,
): Float {
  val wave = sin((phase + meter * MeterOffset) * 2f * PI.toFloat())
  val ripple = sin((phase * MeterRipple + meter) * 2f * PI.toFloat())
  return (MeterRest + MeterSwing * wave + MeterJitter * ripple).coerceIn(0f, 1f)
}

@Composable
private fun rememberReadoutMinimumWidth(
  widest: String = WidestReadout,
  style: TextStyle = Theme.typography.readout,
): Dp {
  val measurer = rememberTextMeasurer()
  val density = LocalDensity.current
  return remember(measurer, widest, style, density) {
    with(density) {
      measurer
        .measure(widest, style)
        .size.width
        .toDp()
    }
  }
}

@Composable
private fun Display(
  readout: () -> String,
  skin: DeckSkin,
  frame: () -> Int,
  show: DisplayShow,
) {
  // As tall as one line of the readout, as deckFixedHeight counts it, even when a glyph comes from a taller fallback font.
  val line =
    with(LocalDensity.current) {
      Theme.typography.readout.lineHeight
        .toDp()
    }
  Box(
    modifier =
      Modifier
        .background(skin.displayGround, Theme.shapes.xs)
        .height(line + Theme.spacing.xxs * 2)
        .padding(horizontal = Theme.spacing.xs),
    contentAlignment = Alignment.CenterStart,
  ) {
    Readout(readout, skin, frame, show.unset)
  }
}

/**
 * A [large] display is the one beside the well, which writes the mode and the counter from its
 * start edge. The wide deck's has room for a [largeCounter] under the mode.
 */
@Composable
private fun Display(
  readout: () -> String,
  status: String,
  skin: DeckSkin,
  frame: () -> Int,
  show: DisplayShow,
  modifier: Modifier = Modifier,
  list: DeckList? = null,
  large: Boolean = false,
  largeCounter: Boolean = large,
) {
  Column(
    modifier =
      modifier
        .background(skin.displayGround, Theme.shapes.xs)
        .opensList(list)
        .padding(horizontal = if (large) Theme.spacing.sm else Theme.spacing.xxs)
        // The tab is as wide as the readout, and the display no wider than it, unless it is the wide deck's.
        .then(if (list != null && !large) Modifier.width(IntrinsicSize.Max) else Modifier),
    verticalArrangement = Arrangement.spacedBy(if (large) Theme.spacing.xxs else 0.dp, Alignment.CenterVertically),
    horizontalAlignment = if (large) Alignment.Start else Alignment.CenterHorizontally,
  ) {
    // With the tab, the three lines are as tall as the keys, so the deck is the same height with or without it.
    val mode: @Composable (Modifier) -> Unit = { modeModifier ->
      Text(
        text = status,
        modifier = modeModifier,
        color = skin.displayGlow,
        style =
          when {
            large -> Theme.typography.readout
            list != null -> Theme.typography.deckStatusTabbed
            else -> Theme.typography.readoutSmall
          },
        maxLines = 1,
      )
    }
    // Only the wide deck's display has room for them, and a counter on drums has no lights.
    if (largeCounter && skin.counter != CounterStyle.Drums) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        mode(Modifier.weight(1f))
        DisplayIndicators(show, skin)
      }
    } else {
      mode(Modifier)
    }
    // A counter on drums keeps its drums, at the size they are made.
    if (largeCounter && skin.counter == CounterStyle.Digits) {
      LargeCounter(readout, skin, show.unset)
    } else {
      Readout(
        readout = readout,
        skin = skin,
        frame = frame,
        unset = show.unset,
        style = if (list != null && !large) Theme.typography.readoutTabbed else Theme.typography.readout,
      )
    }
    if (list != null) ListTab(list.label, skin)
  }
}

/** The counter of the wide deck's display, in its large figures. */
@Composable
private fun LargeCounter(
  readout: () -> String,
  skin: DeckSkin,
  unset: Boolean,
) {
  Text(
    text = if (unset) stringResource(Res.string.deck_clock_unset) else readout(),
    modifier = if (unset) Modifier.unsetClockBlink() else Modifier,
    color = skin.displayGlow,
    style = Theme.typography.readoutLarge,
    maxLines = 1,
  )
}

@Composable
private fun Readout(
  readout: () -> String,
  skin: DeckSkin,
  frame: () -> Int,
  unset: Boolean,
  style: TextStyle = Theme.typography.readout,
) {
  val width = Modifier.widthIn(min = rememberReadoutMinimumWidth())
  when (skin.counter) {
    CounterStyle.Timecode -> {
      Timecode(readout, skin, frame)
    }
    CounterStyle.Digits -> {
      Text(
        text = if (unset) stringResource(Res.string.deck_clock_unset) else readout(),
        modifier = if (unset) width.unsetClockBlink() else width,
        color = skin.displayGlow,
        style = style,
        textAlign = TextAlign.Center,
        maxLines = 1,
      )
    }
    CounterStyle.Drums -> {
      Drums(readout(), skin, style, width)
    }
  }
}

/**
 * The counter with its frames, in smaller figures so its four fields fit the display. Only this
 * text is written again as the frames count.
 */
@Composable
private fun Timecode(
  readout: () -> String,
  skin: DeckSkin,
  frame: () -> Int,
) {
  val style = Theme.typography.timecode
  val figure by remember(frame) { derivedStateOf(frame) }
  Text(
    text = readout().toTimecode(figure),
    modifier = Modifier.widthIn(min = rememberReadoutMinimumWidth(WidestTimecode, style)),
    color = skin.displayGlow,
    style = style,
    textAlign = TextAlign.Center,
    maxLines = 1,
  )
}

/**
 * A mechanical counter: the last four figures of [readout], each on a drum that rolls to its next
 * figure. A drum turns when its figure changes, which is when the drum to its right passes nine.
 * The readout is still what is announced.
 */
@Composable
private fun Drums(
  readout: String,
  skin: DeckSkin,
  style: TextStyle,
  modifier: Modifier = Modifier,
) {
  val figures = remember(readout) { readout.filter(Char::isDigit).takeLast(DrumCount).padStart(DrumCount, '0') }
  Row(
    modifier = modifier.semantics { contentDescription = readout },
    horizontalArrangement = Arrangement.spacedBy(Theme.borders.thin, Alignment.CenterHorizontally),
  ) {
    figures.forEach { figure -> Drum(figure, skin, style) }
  }
}

@Composable
private fun Drum(
  figure: Char,
  skin: DeckSkin,
  style: TextStyle,
) {
  val still = LocalMotionFrozen.current || LocalReducedMotion.current
  val turn = remember { Animatable(1f) }
  var shown by remember { mutableStateOf(figure) }
  var leaving by remember { mutableStateOf(figure) }
  LaunchedEffect(figure) {
    if (figure == shown) return@LaunchedEffect
    leaving = shown
    shown = figure
    if (still) {
      turn.snapTo(1f)
    } else {
      turn.snapTo(0f)
      turn.animateTo(1f, tween(Motion.Fast, easing = Motion.EaseOut))
    }
  }
  Box(
    Modifier
      .background(skin.displayGlow, Theme.shapes.xs)
      .padding(horizontal = Theme.borders.thin)
      .clipToBounds()
      .clearAndSetSemantics {},
  ) {
    Text(
      text = leaving.toString(),
      modifier = Modifier.graphicsLayer { translationY = -size.height * turn.value },
      color = skin.displayGround,
      style = style,
      maxLines = 1,
    )
    Text(
      text = shown.toString(),
      modifier = Modifier.graphicsLayer { translationY = size.height * (1f - turn.value) },
      color = skin.displayGround,
      style = style,
      maxLines = 1,
    )
  }
}

private class PreviewDeck(
  val readout: String,
  val tape: DeckTape? = null,
  val status: String? = null,
  val keys: DeckKeys? = null,
)

private fun previewDeckTape() = DeckTape(label = "Summer 1994", sleeveColor = SleeveColor.Teal, played = { 0.4f })

private fun previewDeckKeys(
  active: TransportButton? = null,
  pending: TransportButton? = null,
  playing: Boolean = false,
  enabled: Boolean = true,
) = DeckKeys(
  onCommand = {},
  onEject = {},
  active = active,
  pending = pending,
  playing = playing,
  enabled = enabled,
)

private class DeckProvider : PreviewParameterProvider<PreviewDeck> {
  override val values =
    sequenceOf(
      PreviewDeck(readout = "-:--:--"),
      PreviewDeck(readout = "0:00:00", tape = previewDeckTape()),
      PreviewDeck(readout = "-:--:--", status = "NO TAPE", keys = previewDeckKeys(enabled = false)),
      PreviewDeck(
        readout = "0:12:34",
        tape = previewDeckTape(),
        status = "PLAY SP",
        keys = previewDeckKeys(active = TransportButton.PlayPause, playing = true),
      ),
      PreviewDeck(
        readout = "0:12:34",
        tape = previewDeckTape(),
        status = "PAUSE SP",
        keys = previewDeckKeys(active = TransportButton.PlayPause),
      ),
      PreviewDeck(
        readout = "0:08:10",
        tape = previewDeckTape(),
        status = "REW",
        keys = previewDeckKeys(active = TransportButton.Rewind),
      ),
      PreviewDeck(
        readout = "0:12:34",
        tape = previewDeckTape(),
        status = "PLAY SP",
        keys =
          previewDeckKeys(
            active = TransportButton.PlayPause,
            pending = TransportButton.FastForward,
            playing = true,
          ),
      ),
    )
}

@Preview(widthDp = 804)
@Composable
private fun DeckWidePreview(
  @PreviewParameter(DeckProvider::class) deck: PreviewDeck,
) {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      Deck(
        readout = deck.readout,
        tape = deck.tape,
        lid = { if (deck.tape == null) 0f else 1f },
        elevation = Theme.elevation.sm,
        status = deck.status,
        keys = deck.keys,
      )
    }
  }
}

@Preview
@Composable
private fun DeckPreview(
  @PreviewParameter(DeckProvider::class) deck: PreviewDeck,
) {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      Deck(
        readout = deck.readout,
        tape = deck.tape,
        lid = { if (deck.tape == null) 0f else 1f },
        elevation = Theme.elevation.sm,
        status = deck.status,
        keys = deck.keys,
      )
    }
  }
}

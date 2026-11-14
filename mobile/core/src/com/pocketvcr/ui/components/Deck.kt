package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_eject
import com.pocketvcr.resources.deck_description
import com.pocketvcr.resources.deck_well_empty
import com.pocketvcr.resources.hardware_brand
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.offsetShadow
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.Duration

private const val WidestReadout = "0:00:00"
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
 * deck's own working keys. Without them nothing on it can be pressed, which is how the intro
 * draws it.
 *
 * [tape] is the cassette in the well. [lid] is how far the lid has swung shut from its rear edge,
 * from 0 (open) to 1 (shut), and is read while drawing so the insert sequence can animate it
 * without recomposing.
 *
 * [status] is the line a deck with keys writes above its [readout]: the mode and the tape speed.
 * [onCassetteBounds] is told where a cassette lies in the well, inside the deck's own bounds, for
 * the takeover, which lands the cassette there.
 */
@Composable
fun Deck(
  readout: String,
  modifier: Modifier = Modifier,
  tape: DeckTape? = null,
  lid: () -> Float = { 0f },
  elevation: Dp = Theme.elevation.none,
  status: String? = null,
  keys: DeckKeys? = null,
  onCassetteBounds: ((Rect) -> Unit)? = null,
) {
  val shape = Theme.shapes.sm
  val outline = Theme.colors.shadow
  val description = stringResource(Res.string.deck_description)
  val placed = remember { CassettePlacement() }
  val reportCassette by rememberUpdatedState(onCassetteBounds)
  val report = { placed.bounds()?.let { reportCassette?.invoke(it) } }
  val foot = Theme.sizes.deckFoot
  val footWidth = Theme.sizes.deckFootWidth
  val inset = deckWellInset()
  val bevel = Theme.borders.thin

  Column(
    modifier =
      modifier
        .padding(bottom = foot)
        .onGloballyPositioned {
          placed.deck = it
          report()
        }.offsetShadow(elevation, shape, outline)
        .drawBehind { drawFeet(foot.toPx(), footWidth.toPx()) }
        .background(HardwareColors.deckFace, shape)
        .border(Theme.borders.regular, outline, shape)
        .drawBehind {
          drawLine(
            color = HardwareColors.shellDetail,
            start = Offset(inset.toPx(), inset.toPx() / 2),
            end = Offset(size.width - inset.toPx(), inset.toPx() / 2),
            strokeWidth = bevel.toPx() / 2,
            cap = StrokeCap.Round,
          )
        }.padding(inset)
        .semantics { contentDescription = description },
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    Well(
      tape = tape,
      lid = lid,
      onCassettePlaced = {
        placed.cassette = it
        report()
      },
      modifier = Modifier.fillMaxWidth().aspectRatio(WellAspect),
    )
    // The order follows the tape, which runs left to right in every language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      if (keys == null) {
        Row { Display(readout) }
      } else {
        KeyRow(readout, status.orEmpty(), keys)
      }
    }
    BrandStrip(lit = tape != null)
  }
}

@Composable
private fun KeyRow(
  readout: String,
  status: String,
  keys: DeckKeys,
) {
  Row(
    modifier = Modifier.height(Theme.sizes.deckKeyRow + Theme.elevation.sm),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    Display(readout, status, Modifier.fillMaxHeight().padding(bottom = Theme.elevation.sm))
    TransportButton.entries.forEach { button ->
      DeckKey(
        button = button,
        keys = keys,
        modifier =
          Modifier
            .weight(if (button == TransportButton.PlayPause) PlayKeyWeight else WindKeyWeight)
            .fillMaxHeight(),
      )
    }
    HardwareKey(
      icon = Icons.Eject,
      contentDescription = stringResource(Res.string.action_eject),
      onClick = keys.onEject,
      modifier = Modifier.weight(EjectKeyWeight).fillMaxHeight(),
    )
  }
}

/** The height a deck of [width] takes when nothing stretches it. */
@Composable
internal fun deckRestHeight(
  width: Dp,
  keyed: Boolean,
): Dp = deckFixedHeight(keyed) + (width - deckWellInset() * 2) / WellAspect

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

/** The height of a deck of [width], given its [fixedHeight] and how far its well is from its sides, in pixels. */
internal fun deckHeightFor(
  width: Float,
  fixedHeight: Float,
  wellInset: Float,
): Float = fixedHeight + (width - 2f * wellInset).coerceAtLeast(0f) / WellAspect

/** Where a cassette lies inside a deck of [width] whose well is [wellInset] from its sides, in pixels. */
internal fun cassettePlaceInDeck(
  width: Float,
  wellInset: Float,
): Rect {
  val well = (width - 2f * wellInset).coerceAtLeast(0f)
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
) {
  listOf(FootInset * size.width, (1f - FootInset) * size.width - width).forEach { left ->
    drawRoundRect(
      color = HardwareColors.slot,
      topLeft = Offset(left, size.height - height),
      size = Size(width, height * 2),
      cornerRadius = CornerRadius(height / 2),
    )
  }
}

@Composable
private fun DeckKey(
  button: TransportButton,
  keys: DeckKeys,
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
    interactionSource = interactionSource,
  )
}

/**
 * The well the cassette lies in. A cassette's place is laid out whether or not one is there, so
 * the takeover can be told where to land it.
 */
@Composable
private fun Well(
  tape: DeckTape?,
  lid: () -> Float,
  onCassettePlaced: (LayoutCoordinates) -> Unit,
  modifier: Modifier = Modifier,
) {
  val frame = Theme.borders.thin
  val shape = Theme.shapes.xs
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
          drawContent()
          drawLid(lid().coerceIn(0f, 1f), frame.toPx())
          drawOutline(
            outline = shape.createOutline(size, layoutDirection, this),
            color = HardwareColors.shellDetail,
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

/** The smoked glass lid, hinged at the rear edge, which is the top. [shut] runs from 0 to 1. */
private fun DrawScope.drawLid(
  shut: Float,
  frame: Float,
) {
  if (shut <= 0f) return
  scale(scaleX = 1f, scaleY = shut, pivot = Offset.Zero) {
    drawRect(HardwareColors.lidSmoke)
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
    drawLine(
      color = HardwareColors.shellDetail,
      start = Offset(0f, size.height - frame / 2),
      end = Offset(size.width, size.height - frame / 2),
      strokeWidth = frame,
    )
  }
}

@Composable
private fun BrandStrip(lit: Boolean) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(
      text = Res.string.hardware_brand,
      modifier = Modifier.weight(1f),
      color = HardwareColors.panelPrint,
      style = Theme.typography.caption,
      maxLines = 1,
    )
    Spacer(
      Modifier
        .size(Theme.sizes.deckLight)
        .background(if (lit) HardwareColors.displayGlow else HardwareColors.shellDetail, Theme.shapes.circle),
    )
  }
}

@Composable
private fun rememberReadoutMinimumWidth(): Dp {
  val style = Theme.typography.readout
  val measurer = rememberTextMeasurer()
  val density = LocalDensity.current
  return remember(measurer, style, density) {
    with(density) {
      measurer
        .measure(WidestReadout, style)
        .size.width
        .toDp()
    }
  }
}

@Composable
private fun Display(readout: String) {
  Box(
    modifier =
      Modifier
        .background(HardwareColors.displayGround, Theme.shapes.xs)
        .padding(horizontal = Theme.spacing.xs, vertical = Theme.spacing.xxs),
  ) {
    Readout(readout)
  }
}

@Composable
private fun Display(
  readout: String,
  status: String,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .background(HardwareColors.displayGround, Theme.shapes.xs)
        .padding(horizontal = Theme.spacing.xxs),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = status,
      color = HardwareColors.displayGlow,
      style = Theme.typography.readoutSmall,
      maxLines = 1,
    )
    Readout(readout)
  }
}

@Composable
private fun Readout(readout: String) {
  Text(
    text = readout,
    modifier = Modifier.widthIn(min = rememberReadoutMinimumWidth()),
    color = HardwareColors.displayGlow,
    style = Theme.typography.readout,
    textAlign = TextAlign.Center,
    maxLines = 1,
  )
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

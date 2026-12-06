package com.pocketvcr.ui.hardware.deck

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.offsetShadow
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.deck_description
import com.pocketvcr.ui.copy.timecodeFrame
import com.pocketvcr.ui.drawing.BoundsProbe
import com.pocketvcr.ui.hardware.CounterStyle
import com.pocketvcr.ui.hardware.DeckSkin
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.LocalKeySkin
import com.pocketvcr.ui.hardware.LocalStacked
import com.pocketvcr.ui.hardware.cassette.CassetteReels
import com.pocketvcr.ui.hardware.cassette.TapeReels
import com.pocketvcr.ui.hardware.drawEars
import com.pocketvcr.ui.hardware.eachFoot
import com.pocketvcr.ui.hardware.hardware
import com.pocketvcr.ui.hardware.squared
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

private const val EarShare = 0.6f

@Immutable
internal data class DeckTape(
  val label: String,
  val sleeveColor: SleeveColor,
  val played: () -> Float = { 0f },
  val runtime: Duration = TapeReels.StandardRuntime,
  val reels: CassetteReels = CassetteReels.Resting,
)

/**
 * Draws the VCR's front panel. Without [keys] nothing on it can be pressed. [lid], from 0, open, to 1, shut, is read
 * while drawing so the insert sequence animates it without recomposing. [readout] is read by the counter alone, so a
 * counting deck writes only its counter again. [onCassetteBounds] is told where the cassette lies, in the deck's own
 * bounds, so the takeover can land one there. A deck with keys at least `sizes.deckWideMin` wide lays itself out
 * wide, deciding from its own width so the takeover's copy is arranged as the deck it covers.
 */
@Composable
internal fun VcrDeck(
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
  val placed = remember { BoundsProbe() }
  val reportCassette by rememberUpdatedState(onCassetteBounds)
  val report = remember { { placed.bounds()?.let { reportCassette?.invoke(it) } } }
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
          placed.outer = it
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
      DeckDisplayShow(
        unset = clockUnset && skin.counter == CounterStyle.Digits,
        tapeIn = tape != null,
        run = tapeRun(keys),
      )
    val well: @Composable (Modifier) -> Unit = { wellModifier ->
      DeckWell(
        tape = tape,
        lid = lid,
        skin = skin,
        onCassettePlaced = {
          placed.inner = it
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
            DeckDisplay(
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
              DeckTransportKeys(keys, skin)
            }
            DeckBrandStrip(lit = tape != null, playing = playing, skin = skin)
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
            DeckDisplay(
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
            DeckTransportKeys(keys, skin)
          }
          DeckBrandStrip(lit = tape != null, playing = playing, skin = skin)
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
            Row { DeckDisplay(readout, skin, frame, show) }
          } else {
            KeyRow(readout, status.orEmpty(), keys, skin, list, frame, show)
          }
        }
        DeckBrandStrip(lit = tape != null, playing = playing, skin = skin)
      }
    }
  }
}

@Composable
internal fun VcrDeck(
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
  VcrDeck(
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
  show: DeckDisplayShow,
) {
  // The row grows when text is large, and not otherwise.
  Row(
    modifier = Modifier.heightIn(min = Theme.sizes.deckKeyRow + Theme.elevation.sm).height(IntrinsicSize.Min),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    DeckDisplay(readout, status, skin, frame, show, Modifier.fillMaxHeight().padding(bottom = Theme.elevation.sm), list)
    DeckTransportKeys(keys, skin)
  }
}

// The panel is drawn over the feet's upper half, and they stand on its shadow.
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
  eachFoot(width) { foot(it) }
}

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

private class PreviewVcrDeck(
  val readout: String,
  val tape: DeckTape? = null,
  val status: String? = null,
  val keys: DeckKeys? = null,
  val list: DeckList? = null,
  val clockUnset: Boolean = false,
  val style: DeckStyle = DeckStyle.Rental,
  // Shut with a tape in and open without, unless given.
  val lid: Float? = null,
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

private fun previewPlaying(style: DeckStyle = DeckStyle.Rental) =
  PreviewVcrDeck(
    readout = "0:12:34",
    tape = previewDeckTape(),
    status = "PLAY SP",
    keys = previewDeckKeys(active = TransportButton.PlayPause, playing = true),
    style = style,
  )

private class VcrDeckProvider : PreviewParameterProvider<PreviewVcrDeck> {
  override val values =
    sequenceOf(
      PreviewVcrDeck(readout = "-:--:--"),
      PreviewVcrDeck(readout = "12:00", clockUnset = true),
      PreviewVcrDeck(readout = "0:00:00", tape = previewDeckTape()),
      PreviewVcrDeck(readout = "-:--:--", status = "NO TAPE", keys = previewDeckKeys(enabled = false)),
      previewPlaying(),
      PreviewVcrDeck(
        readout = "0:12:34",
        tape = previewDeckTape(),
        status = "PAUSE SP",
        keys = previewDeckKeys(active = TransportButton.PlayPause),
      ),
      PreviewVcrDeck(
        readout = "0:08:10",
        tape = previewDeckTape(),
        status = "REW",
        keys = previewDeckKeys(active = TransportButton.Rewind),
      ),
      PreviewVcrDeck(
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
      PreviewVcrDeck(
        readout = "0:12:34",
        tape = previewDeckTape(),
        status = "PLAY SP",
        keys = previewDeckKeys(active = TransportButton.PlayPause, playing = true),
        list = DeckList(label = "3 OF 5", description = "Video 3 of 5", onOpen = {}),
      ),
    ) +
      DeckStyle.entries
        .asSequence()
        .drop(1)
        .map { previewPlaying(it) } +
      sequenceOf(
        // The Gold card's gate lifted, empty and with a tape sliding in.
        PreviewVcrDeck(readout = "-:--:--", style = DeckStyle.GoldCard),
        PreviewVcrDeck(readout = "-:--:--", tape = previewDeckTape(), style = DeckStyle.GoldCard, lid = 0f),
        PreviewVcrDeck(readout = "-:--:--", tape = previewDeckTape(), style = DeckStyle.GoldCard, lid = 0.5f),
      )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun VcrDeckPreview(
  @PreviewParameter(VcrDeckProvider::class) deck: PreviewVcrDeck,
) {
  PreviewTheme(fillWindow = false) { PreviewVcrDeckView(deck) }
}

@Preview(widthDp = PreviewSizes.LandscapeWidth)
@Composable
private fun VcrDeckWidePreview(
  @PreviewParameter(VcrDeckProvider::class) deck: PreviewVcrDeck,
) {
  PreviewTheme(fillWindow = false) { PreviewVcrDeckView(deck) }
}

@LargeTextPreview
@Composable
private fun VcrDeckLargeTextPreview() {
  PreviewTheme(fillWindow = false) { PreviewVcrDeckView(previewPlaying()) }
}

@Composable
private fun PreviewVcrDeckView(deck: PreviewVcrDeck) {
  CompositionLocalProvider(LocalHardwareSet provides deck.style.hardware) {
    VcrDeck(
      readout = deck.readout,
      tape = deck.tape,
      lid = { deck.lid ?: if (deck.tape == null) 0f else 1f },
      elevation = Theme.elevation.sm,
      status = deck.status,
      keys = deck.keys,
      list = deck.list,
      clockUnset = deck.clockUnset,
    )
  }
}

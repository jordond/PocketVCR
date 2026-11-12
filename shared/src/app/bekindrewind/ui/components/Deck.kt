package app.bekindrewind.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.deck_description
import app.bekindrewind.resources.deck_slot_empty
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.theme.SleeveColor
import app.bekindrewind.ui.theme.Theme
import app.bekindrewind.ui.theme.offsetShadow
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

private const val WidestReadout = "0:00:00"
private const val FlapGlintFraction = 0.3f

@Immutable
data class DeckTape(
  val label: String,
  val sleeveColor: SleeveColor,
  val played: () -> Float = { 0f },
  val runtime: Duration = TapeReels.StandardRuntime,
  val winding: Boolean = false,
)

/**
 * The front panel of the VCR: the cassette slot and the display. It has no buttons of its own,
 * because the transport buttons are print, not hardware.
 *
 * [tape] is the cassette in the slot, shown by its spine. [flap] is how far the slot's flap has
 * swung shut, from 0 (open) to 1 (shut), and is read while drawing so the insert sequence can
 * animate it without recomposing. Beside the spine a small window shows the reels, which turn as
 * the tape's [DeckTape.played] moves and blur while [DeckTape.winding].
 */
@Composable
fun Deck(
  readout: String,
  modifier: Modifier = Modifier,
  tape: DeckTape? = null,
  flap: () -> Float = { 0f },
  elevation: Dp = Theme.elevation.none,
) {
  val shape = Theme.shapes.sm
  val outline = Theme.colors.shadow
  val description = stringResource(Res.string.deck_description)

  Row(
    modifier =
      modifier
        .offsetShadow(elevation, shape, outline)
        .background(HardwareColors.deckFace, shape)
        .border(Theme.borders.regular, outline, shape)
        .padding(Theme.borders.regular + Theme.spacing.xs)
        .semantics { contentDescription = description },
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Slot(tape = tape, flap = flap, modifier = Modifier.weight(1f))
    Display(readout)
  }
}

@Composable
private fun Slot(
  tape: DeckTape?,
  flap: () -> Float,
  modifier: Modifier = Modifier,
) {
  val edge = Theme.borders.thin
  val emptyDescription = stringResource(Res.string.deck_slot_empty)

  Box(
    modifier =
      modifier
        .height(Theme.sizes.deckSlot)
        .clip(Theme.shapes.xs)
        .background(HardwareColors.slot)
        .then(
          if (tape == null) {
            Modifier.semantics { contentDescription = emptyDescription }
          } else {
            Modifier
          },
        ).drawWithContent {
          drawContent()
          val shut = flap().coerceIn(0f, 1f)
          if (shut > 0f) {
            val flapHeight = size.height * shut
            drawRect(HardwareColors.flapGlass, size = Size(size.width, flapHeight))
            drawRect(HardwareColors.flapGlint, size = Size(size.width, flapHeight * FlapGlintFraction))
            drawLine(
              color = HardwareColors.shellDetail,
              start = Offset(0f, flapHeight - edge.toPx() / 2),
              end = Offset(size.width, flapHeight - edge.toPx() / 2),
              strokeWidth = edge.toPx(),
            )
          }
        },
    contentAlignment = Alignment.Center,
  ) {
    if (tape != null) {
      Row(
        modifier = Modifier.padding(Theme.spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ReelWindow(
          played = tape.played,
          runtime = tape.runtime,
          winding = tape.winding,
          modifier = Modifier.fillMaxHeight(),
        )
        Cassette(
          label = tape.label,
          sleeveColor = tape.sleeveColor,
          modifier = Modifier.weight(1f),
          view = CassetteView.Spine,
        )
      }
    }
  }
}

/** The deck's own measurements, in pixels, that place its slot inside its bounds. */
@Immutable
internal data class DeckSlotMetrics(
  val inset: Float,
  val gap: Float,
  val displayWidth: Float,
  val slotHeight: Float,
)

/** The slot fills the deck's width inside its [DeckSlotMetrics.inset] except for the display and the gap before it. */
internal fun DeckSlotMetrics.slotIn(deck: Rect): Rect {
  val left = deck.left + inset
  val right = (deck.right - inset - displayWidth - gap).coerceAtLeast(left)
  return Rect(left, deck.center.y - slotHeight / 2f, right, deck.center.y + slotHeight / 2f)
}

@Composable
internal fun rememberDeckSlotMetrics(): DeckSlotMetrics {
  val density = LocalDensity.current
  val inset = Theme.borders.regular + Theme.spacing.xs
  val gap = Theme.spacing.sm
  val displayWidth = rememberReadoutMinimumWidth() + Theme.spacing.xs * 2
  val slotHeight = Theme.sizes.deckSlot
  return remember(density, inset, gap, displayWidth, slotHeight) {
    with(density) {
      DeckSlotMetrics(inset.toPx(), gap.toPx(), displayWidth.toPx(), slotHeight.toPx())
    }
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
  val style = Theme.typography.readout
  val minimumWidth = rememberReadoutMinimumWidth()

  Box(
    modifier =
      Modifier
        .background(HardwareColors.displayGround, Theme.shapes.xs)
        .padding(horizontal = Theme.spacing.xs, vertical = Theme.spacing.xxs),
  ) {
    Text(
      text = readout,
      modifier = Modifier.widthIn(min = minimumWidth),
      color = HardwareColors.displayGlow,
      style = style,
      textAlign = TextAlign.Center,
      maxLines = 1,
    )
  }
}

package app.bekindrewind.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_eject
import app.bekindrewind.resources.deck_description
import app.bekindrewind.resources.deck_slot_empty
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.theme.SleeveColor
import app.bekindrewind.ui.theme.Theme
import app.bekindrewind.ui.theme.offsetShadow
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

private const val WidestReadout = "0:00:00"
private const val FlapGlintFraction = 0.3f
private const val PlayKeyWeight = 1.5f

@Immutable
data class DeckTape(
  val label: String,
  val sleeveColor: SleeveColor,
  val played: () -> Float = { 0f },
  val runtime: Duration = TapeReels.StandardRuntime,
  val winding: Boolean = false,
)

/**
 * The working keys of a deck: eject beside the slot, and rewind, play and pause, and fast
 * forward beside the display.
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
 * The front panel of the VCR: the cassette slot and the display, and with [keys] the deck's own
 * working keys in a second row. Without them it is one row and nothing on it can be
 * pressed, which is how the intro draws it.
 *
 * [tape] is the cassette in the slot, shown by its spine. [flap] is how far the slot's flap has
 * swung shut, from 0 (open) to 1 (shut), and is read while drawing so the insert sequence can
 * animate it without recomposing. Beside the spine a small window shows the reels, which turn as
 * the tape's [DeckTape.played] moves and blur while [DeckTape.winding].
 *
 * [status] is the line a deck with keys writes above its [readout]: the mode and the tape speed.
 * [onSlotBounds] is told where the slot is inside the deck's own bounds, for the takeover, which
 * lands the cassette in it.
 */
@Composable
fun Deck(
  readout: String,
  modifier: Modifier = Modifier,
  tape: DeckTape? = null,
  flap: () -> Float = { 0f },
  elevation: Dp = Theme.elevation.none,
  status: String? = null,
  keys: DeckKeys? = null,
  onSlotBounds: ((Rect) -> Unit)? = null,
) {
  val shape = Theme.shapes.sm
  val outline = Theme.colors.shadow
  val description = stringResource(Res.string.deck_description)
  val placed = remember { SlotPlacement() }
  val reportSlot by rememberUpdatedState(onSlotBounds)
  val report = { placed.bounds()?.let { reportSlot?.invoke(it) } }
  val slot =
    Modifier.onGloballyPositioned {
      placed.slot = it
      report()
    }
  val frame =
    modifier
      .onGloballyPositioned {
        placed.deck = it
        report()
      }.offsetShadow(elevation, shape, outline)
      .background(HardwareColors.deckFace, shape)
      .border(Theme.borders.regular, outline, shape)
      .padding(Theme.borders.regular + Theme.spacing.xs)
      .semantics { contentDescription = description }

  if (keys == null) {
    Row(
      modifier = frame,
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Slot(tape = tape, flap = flap, modifier = slot.weight(1f).height(Theme.sizes.deckSlot))
      Display(readout)
    }
    return
  }

  Column(modifier = frame, verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Slot(tape = tape, flap = flap, modifier = slot.weight(1f).height(Theme.sizes.deckSlotKeyed))
      HardwareKey(
        icon = Icons.Eject,
        contentDescription = stringResource(Res.string.action_eject),
        onClick = keys.onEject,
        modifier = Modifier.size(Theme.sizes.deckEjectKey, Theme.sizes.deckSlotKeyed),
      )
    }
    // The order follows the tape, which runs left to right in every language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Row(
        modifier = Modifier.height(Theme.sizes.deckKeys),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
      ) {
        Display(readout, status.orEmpty(), Modifier.fillMaxHeight())
        TransportButton.entries.forEach { button ->
          DeckKey(
            button = button,
            keys = keys,
            modifier =
              Modifier
                .weight(if (button == TransportButton.PlayPause) PlayKeyWeight else 1f)
                .fillMaxHeight(),
          )
        }
      }
    }
  }
}

/** The height a deck takes when nothing stretches it. */
@Composable
internal fun deckRestHeight(keyed: Boolean): Dp {
  val frame = (Theme.borders.regular + Theme.spacing.xs) * 2
  return if (keyed) {
    frame + Theme.sizes.deckSlotKeyed + Theme.spacing.sm + Theme.sizes.deckKeys
  } else {
    frame + Theme.sizes.deckSlot
  }
}

private class SlotPlacement {
  var deck: LayoutCoordinates? = null
  var slot: LayoutCoordinates? = null

  fun bounds(): Rect? {
    val deck = deck?.takeIf { it.isAttached } ?: return null
    val slot = slot?.takeIf { it.isAttached } ?: return null
    return deck.localBoundingBoxOf(slot, clipBounds = false)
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
        .widthIn(min = Theme.sizes.deckDisplayKeyed)
        .background(HardwareColors.displayGround, Theme.shapes.xs)
        .padding(horizontal = Theme.spacing.xs),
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

package com.pocketvcr.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.dubbing_copy_name
import com.pocketvcr.resources.dubbing_deck_copy
import com.pocketvcr.resources.dubbing_deck_tape
import com.pocketvcr.resources.dubbing_description
import com.pocketvcr.resources.dubbing_out_in
import com.pocketvcr.resources.dubbing_play
import com.pocketvcr.resources.dubbing_rec
import com.pocketvcr.resources.dubbing_rec_lit
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.ktx.rememberLoopPhase
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource

/** The gap between the two decks, which the cable spans. */
private val CableGap = 40.dp

/** One loop of the cable's dashes running from the tape's deck to the copy's. */
private const val CableFlowMillis = 900

/** The dash and the gap of the cable, as shares of its stroke, as the board's `3 15` on a 6 wide cable. */
private const val DashShare = 0.5f
private const val GapShare = 2.5f

/** The share of a blink the REC lamp is lit. */
private const val RecLit = 0.5f

/**
 * Tape to tape: while a copy is made, two decks wired together. The first plays the tape,
 * [label] in its [sleeveColor]; the second records the copy, a teal cassette labelled "[label]
 * (copy)", with its REC lamp blinking. A cable runs between them with its dashes flowing from the
 * first to the second. Both decks' reels follow [played], the copy's progress from 0 to 1, which is
 * read while drawing, so a step of progress does not recompose.
 *
 * With reduced motion nothing blinks and the cable is still; the reels still show the progress.
 * With motion frozen, as under automation, the same.
 */
@Composable
fun DubbingDecks(
  label: String,
  sleeveColor: SleeveColor,
  played: () -> Float,
  modifier: Modifier = Modifier,
) {
  val still = LocalMotionFrozen.current || LocalReducedMotion.current
  val blink = rememberLoopPhase(Motion.BlinkLoop, label = "DubbingRec", frozenPhase = if (still) 0f else null)
  val flow = rememberLoopPhase(CableFlowMillis, label = "DubbingCable", frozenPhase = if (still) 0f else null)
  val play = stringResource(Res.string.dubbing_play)
  val rec = stringResource(Res.string.dubbing_rec)
  val recLit = stringResource(Res.string.dubbing_rec_lit)
  val copy = stringResource(Res.string.dubbing_copy_name, label)
  val description = stringResource(Res.string.dubbing_description, label)
  val playing = remember(play) { { play } }
  val recording = remember(rec, recLit, blink) { { if (blink.value < RecLit) recLit else rec } }
  val cable = Theme.colors.highlight
  val stroke = Theme.borders.regular

  Column(
    modifier = modifier.semantics { contentDescription = description },
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      stringResource(Res.string.dubbing_out_in),
      modifier = Modifier.clearAndSetSemantics {},
      color = Theme.colors.contentMuted,
      style = Theme.typography.caption,
    )
    Row(
      modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
      verticalAlignment = Alignment.CenterVertically,
    ) {
      DubbingDeck(
        caption = stringResource(Res.string.dubbing_deck_tape),
        readout = playing,
        tape = DeckTape(label = label, sleeveColor = sleeveColor, played = played),
        modifier = Modifier.weight(1f),
      )
      Canvas(Modifier.width(CableGap).height(CableGap)) {
        val width = stroke.toPx()
        val dash = width * DashShare * 2f
        val gap = width * GapShare * 2f
        val period = dash + gap
        drawLine(
          color = cable,
          start = Offset(0f, size.height / 2f),
          end = Offset(size.width, size.height / 2f),
          strokeWidth = width,
          cap = StrokeCap.Round,
          // The phase runs backwards, so the dashes travel from the tape's deck to the copy's.
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), phase = -flow.value * period),
        )
      }
      DubbingDeck(
        caption = stringResource(Res.string.dubbing_deck_copy),
        readout = recording,
        tape = DeckTape(label = copy, sleeveColor = SleeveColor.Teal, played = played),
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun DubbingDeck(
  caption: String,
  readout: () -> String,
  tape: DeckTape,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(Modifier.padding(end = Theme.elevation.md, bottom = Theme.elevation.md)) {
      Deck(
        readout = readout,
        tape = tape,
        lid = { 1f },
        elevation = Theme.elevation.md,
        modifier = Modifier.fillMaxWidth(),
      )
    }
    Text(caption, color = Theme.colors.contentMuted, style = Theme.typography.caption)
  }
}

@Composable
private fun DubbingDecksPreview(played: Float) {
  Theme(ground = com.pocketvcr.ui.theme.Ground.Night) {
    com.pocketvcr.ui.kit.Ground(com.pocketvcr.ui.theme.Ground.Night) {
      DubbingDecks(
        label = "Lake weekend",
        sleeveColor = SleeveColor.Magenta,
        played = { played },
        modifier = Modifier.width(720.dp).padding(Theme.spacing.lg),
      )
    }
  }
}

@Preview
@Composable
private fun DubbingDecksStartPreview() = DubbingDecksPreview(0f)

@Preview
@Composable
private fun DubbingDecksHalfPreview() = DubbingDecksPreview(0.5f)

@Preview
@Composable
private fun DubbingDecksDonePreview() = DubbingDecksPreview(1f)

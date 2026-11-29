package com.pocketvcr.ui.hardware.deck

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
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.rememberLoopPhase
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.dubbing_copy_name
import com.pocketvcr.resources.dubbing_deck_copy
import com.pocketvcr.resources.dubbing_deck_tape
import com.pocketvcr.resources.dubbing_description
import com.pocketvcr.resources.dubbing_out_in
import com.pocketvcr.resources.dubbing_play
import com.pocketvcr.resources.dubbing_rec
import com.pocketvcr.resources.dubbing_rec_lit
import org.jetbrains.compose.resources.stringResource

private val CableGap = 40.dp

private const val CableFlowMillis = 900

// Shares of the cable's stroke, as the board's `3 15` on a 6 wide cable.
private const val DashShare = 0.5f
private const val GapShare = 2.5f

private const val RecLit = 0.5f

/**
 * Reads [played], the copy's progress from 0 to 1, while drawing, so a step of progress does not recompose. With
 * reduced or frozen motion nothing blinks and the cable is still, and the reels still show the progress.
 */
@Composable
internal fun DubbingDecks(
  label: String,
  sleeveColor: SleeveColor,
  played: () -> Float,
  modifier: Modifier = Modifier,
) {
  val still = skipMotion()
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
      VcrDeck(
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

private class PreviewDubbingDecks(
  val played: Float,
)

private class DubbingDecksProvider : PreviewParameterProvider<PreviewDubbingDecks> {
  override val values = sequenceOf(0f, 0.5f, 1f).map(::PreviewDubbingDecks)
}

@Preview(widthDp = PreviewSizes.LandscapeWidth)
@Composable
private fun DubbingDecksPreview(
  @PreviewParameter(DubbingDecksProvider::class) dubbing: PreviewDubbingDecks,
) {
  PreviewTheme(ground = Ground.Night) {
    DubbingDecks(
      label = "Lake weekend",
      sleeveColor = SleeveColor.Magenta,
      played = { dubbing.played },
      modifier = Modifier.fillMaxWidth().padding(Theme.spacing.lg),
    )
  }
}

@LargeTextPreview
@Composable
private fun DubbingDecksLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    DubbingDecks(
      label = "Grandma's eightieth birthday",
      sleeveColor = SleeveColor.Magenta,
      played = { 0.5f },
      modifier = Modifier.fillMaxWidth().padding(Theme.spacing.lg),
    )
  }
}

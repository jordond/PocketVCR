package com.pocketvcr.ui.sleeve

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.ui.hardware.cassette.LabelStripe

// The least of the stripe a video takes, so a short one beside a long one can still be seen.
private const val LeastShare = 0.06f
private const val DashInStrokes = 2f

/**
 * Holds one video's piece of a tape's stripe: its [share] of the stripe's length, which add up to 1, and its
 * [color], which only a video that plays has.
 */
@Immutable
internal data class SleeveBlock(
  val state: State,
  val share: Float,
  val color: SleeveColor? = null,
) {
  enum class State {
    Ready,

    NotReady,
    Missing,
  }
}

/**
 * Gives null for a tape of one video, whose stripe is drawn whole. A gone video is [SleeveBlock.State.Missing]
 * whether or not it is ready, and one in [unmade] is [SleeveBlock.State.NotReady] though it is still marked ready, as
 * the count beside the stripe has it. Each video's share is its trimmed length's, and the videos that play take
 * [partColors] in order, as their numbers on the tape do.
 */
internal fun sleeveBlocks(
  sleeve: Sleeve,
  parts: List<TapePart>,
  gone: Set<PartId>,
  unmade: Set<PartId> = emptySet(),
): List<SleeveBlock>? {
  if (parts.size < 2) return null
  val states =
    parts.map { part ->
      when {
        part.id in gone -> SleeveBlock.State.Missing
        !part.ready || part.id in unmade -> SleeveBlock.State.NotReady
        else -> SleeveBlock.State.Ready
      }
    }
  val colors = partColors(sleeve, states.count { it == SleeveBlock.State.Ready }).iterator()
  val shares = stripeShares(parts.map { it.length.inWholeMilliseconds })
  return states.mapIndexed { index, state ->
    SleeveBlock(state, shares[index], if (state == SleeveBlock.State.Ready) colors.next() else null)
  }
}

/**
 * Shares the stripe by [lengths], with none under [LeastShare] while there is room for that, and evenly when no
 * length is known.
 */
internal fun stripeShares(lengths: List<Long>): List<Float> {
  val total = lengths.sum()
  if (lengths.isEmpty()) return emptyList()
  if (total <= 0L) return List(lengths.size) { 1f / lengths.size }
  val least = minOf(LeastShare, 1f / lengths.size)
  val raised = lengths.map { maxOf(it.toFloat() / total, least) }
  val sum = raised.sum()
  return raised.map { it / sum }
}

/**
 * Gives the cassette's label the same pieces: a video that plays in its colour, a gone one in [missing], and one
 * not made yet left as the label's paper.
 */
internal fun List<SleeveBlock>.labelStripes(missing: Color): List<LabelStripe> =
  map { block ->
    val fill =
      when (block.state) {
        SleeveBlock.State.Ready -> block.color?.fill
        SleeveBlock.State.NotReady -> null
        SleeveBlock.State.Missing -> missing
      }
    LabelStripe(block.share, fill)
  }

/**
 * Draws each block across its share of the width: [ready] for a video that plays, a dashed outline in [edge] on
 * [paper] for one not made yet, and [missing] for a gone one. A block that becomes ready fills from its start.
 */
@Composable
internal fun Modifier.drawSleeveBlocks(
  blocks: List<SleeveBlock>,
  paper: Color,
  edge: Color,
  edgeWidth: Dp,
  missing: Color,
  ready: DrawScope.(SleeveBlock) -> Unit,
): Modifier {
  val reduced = LocalReducedMotion.current
  val filled =
    blocks.map { block ->
      animateFloatAsState(
        targetValue = if (block.state == SleeveBlock.State.Ready) 1f else 0f,
        animationSpec = if (reduced) snap() else tween(Motion.Base, easing = Motion.EaseOut),
        label = "SleeveBlockFill",
      )
    }
  return drawBehind {
    val stroke = edgeWidth.toPx()
    var left = 0f
    blocks.forEachIndexed { index, block ->
      val width = size.width * block.share
      val fill = filled[index].value
      translate(left = left) {
        clipRect(0f, 0f, width, size.height) {
          if (block.state == SleeveBlock.State.Missing) {
            drawRect(missing, size = Size(width, size.height))
          } else if (fill < 1f) {
            drawRect(paper, size = Size(width, size.height))
            drawRect(
              edge,
              topLeft = Offset(stroke / 2, stroke / 2),
              size = Size(width - stroke, size.height - stroke),
              style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(FloatArray(2) { stroke * DashInStrokes })),
            )
          }
        }
        if (fill > 0f && block.state != SleeveBlock.State.Missing) {
          clipRect(0f, 0f, width * fill, size.height) { ready(block) }
        }
      }
      left += width
    }
  }
}

/**
 * Gives blocks of equal share in these states, for a preview.
 */
internal fun sampleSleeveBlocks(
  vararg states: SleeveBlock.State =
    arrayOf(SleeveBlock.State.Ready, SleeveBlock.State.Ready, SleeveBlock.State.NotReady, SleeveBlock.State.Missing),
  sleeve: Sleeve = Sleeve.Magenta,
): List<SleeveBlock> {
  val colors = partColors(sleeve, states.size).iterator()
  return states.map { state ->
    SleeveBlock(state, 1f / states.size, if (state == SleeveBlock.State.Ready) colors.next() else null)
  }
}

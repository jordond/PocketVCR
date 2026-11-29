package com.pocketvcr.ui.sleeve

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart

@Immutable
internal enum class SleeveBlock {
  Ready,

  NotReady,
  Missing,
}

/**
 * Gives null for a tape of one video, whose stripe is drawn whole. A gone video is [SleeveBlock.Missing] whether or
 * not it is ready, and one in [unmade] is [SleeveBlock.NotReady] though it is still marked ready, as the count beside
 * the stripe has it.
 */
internal fun sleeveBlocks(
  parts: List<TapePart>,
  gone: Set<PartId>,
  unmade: Set<PartId> = emptySet(),
): List<SleeveBlock>? =
  if (parts.size < 2) {
    null
  } else {
    parts.map { part ->
      when {
        part.id in gone -> SleeveBlock.Missing
        !part.ready || part.id in unmade -> SleeveBlock.NotReady
        else -> SleeveBlock.Ready
      }
    }
  }

internal fun Modifier.drawSleeveBlocks(
  blocks: List<SleeveBlock>,
  gap: Dp,
  paper: Color,
  edge: Color,
  edgeWidth: Dp,
  missing: Color,
  ready: DrawScope.() -> Unit,
): Modifier =
  drawBehind {
    val space = gap.toPx()
    val width = (size.width - space * (blocks.size - 1)) / blocks.size
    val stroke = edgeWidth.toPx()
    blocks.forEachIndexed { index, block ->
      translate(left = index * (width + space)) {
        clipRect(0f, 0f, width, size.height) {
          when (block) {
            SleeveBlock.Ready -> {
              ready()
            }
            SleeveBlock.NotReady -> {
              drawRect(paper, size = Size(width, size.height))
              drawRect(
                edge,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(width - stroke, size.height - stroke),
                style = Stroke(stroke),
              )
            }
            SleeveBlock.Missing -> {
              drawRect(missing, size = Size(width, size.height))
            }
          }
        }
      }
    }
  }

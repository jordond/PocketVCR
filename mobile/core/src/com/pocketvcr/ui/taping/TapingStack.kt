package com.pocketvcr.ui.taping

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.ui.hardware.cassette.LabelStripe
import com.pocketvcr.ui.sequence.easeBoth
import com.pocketvcr.ui.sleeve.partColors
import com.pocketvcr.ui.sleeve.sleeve

/**
 * Holds what the stack of an add of several is drawn from: the grid [cells] the videos leave, in order, how many
 * [videos] the add has, how many the tape [held] before, and the colour of every video on the tape, those it held
 * first.
 */
@Immutable
internal data class TapingGather(
  val cells: List<FlightCell?>,
  val videos: Int,
  val held: Int,
  val colors: List<SleeveColor>,
) {
  companion object {
    fun of(
      several: SeveralRun,
      sleeveColor: SleeveColor,
    ): TapingGather {
      val held = (several.count.tapeTotal - several.videos).coerceAtLeast(0)
      return TapingGather(several.cells, several.videos, held, partColors(sleeveColor.sleeve, held + several.videos))
    }
  }
}

/**
 * Tells the overlay where the beats are. [moment] and [leftOff] are read only while drawing.
 */
@Stable
internal class TapingBeats(
  val gather: TapingGather,
  val moment: () -> BeatMoment,
  val leftOff: () -> Int,
) {
  /**
   * Counts the videos of the add that go on the tape.
   */
  fun going(): Int = (gather.videos - leftOff()).coerceAtLeast(0)

  /**
   * Fills the label's stripe one video at a time: the tape's own videos are there from the start, and each video of
   * the add fills over its beat.
   */
  fun stripes(): List<LabelStripe> {
    val now = moment()
    val total = gather.held + going()
    if (total == 0) return emptyList()
    return List(total) { index ->
      val place = index - gather.held
      val filled =
        when {
          place < now.done -> 1f
          place == now.playing -> easeBoth(now.progress.coerceIn(0f, 1f))
          else -> 0f
        }
      LabelStripe(1f / total, gather.colors[index].fill, filled)
    }
  }

  /**
   * Winds the reels a video's share on each beat.
   */
  fun wound(): Float {
    val now = moment()
    val going = going()
    if (going == 0) return 0f
    val through = if (now.playing != null) now.progress.coerceIn(0f, 1f) else 0f
    return ((now.done + through) / going).coerceIn(0f, 1f)
  }
}

/**
 * Draws the videos of the add as a fanned stack of numbered cards. A card flies from its cell while the stack is
 * gathered, waits for its beat, and dives into the cassette on it. [rootOffset] is the overlay's place in the root,
 * which the cells are measured in.
 */
@Composable
internal fun TapingStack(
  stage: TapingStage,
  progress: () -> Float,
  beats: TapingBeats,
  rootOffset: () -> Offset,
  choreography: () -> TapingChoreography,
) {
  val colors = Ground.Takeover.colors
  val gather = beats.gather
  val measurer = rememberTextMeasurer()
  val style = Theme.typography.buttonSmall
  val numbers =
    remember(gather, style) {
      List(gather.videos) { index ->
        val color = gather.colors[gather.held + index]
        measurer.measure((gather.held + index + 1).toString(), style.copy(color = color.content))
      }
    }
  val outlineWidth = Theme.borders.regular
  val raised = Theme.elevation.sm
  val mark = Theme.sizes.stripMark
  Spacer(
    Modifier.fillMaxSize().drawBehind {
      val current = choreography()
      val now = beats.moment()
      val offset = rootOffset()
      // Later cards lie on earlier ones, and the one being wound on is over them all.
      val waiting = (now.done until beats.going()).filter { it != now.playing }
      (waiting + listOfNotNull(now.playing)).forEach { index ->
        val frame =
          if (index == now.playing) {
            current.dived(index, gather.videos, now.progress)
          } else {
            val cell =
              gather.cells
                .getOrNull(index)
                ?.bounds
                ?.translate(-offset)
            current.gathered(index, gather.videos, cell, stage, progress())
          }
        drawCard(
          frame = frame,
          picture = gather.cells.getOrNull(index)?.picture,
          paper = colors.contentMuted,
          outline = colors.outline,
          shadow = colors.shadow,
          outlineWidth = outlineWidth.toPx(),
          raised = raised.toPx(),
          markFill = gather.colors[gather.held + index].fill,
          markRadius = mark.toPx() / 2f,
          number = numbers[index],
        )
      }
    },
  )
}

private fun DrawScope.drawCard(
  frame: CardFrame,
  picture: ImageBitmap?,
  paper: Color,
  outline: Color,
  shadow: Color,
  outlineWidth: Float,
  raised: Float,
  markFill: Color,
  markRadius: Float,
  number: TextLayoutResult,
) {
  if (frame.alpha <= 0f || frame.size.width <= 0f) return
  val rect = Rect(frame.center - Offset(frame.size.width, frame.size.height) / 2f, frame.size)
  rotate(frame.rotation, frame.center) {
    drawRect(shadow.copy(alpha = frame.alpha), rect.topLeft + Offset(raised, raised), rect.size)
    if (picture != null) {
      drawPicture(picture, PictureFrame(rect, frame.alpha), outline, outlineWidth)
    } else {
      drawRect(paper.copy(alpha = frame.alpha), rect.topLeft, rect.size)
      drawRect(
        outline.copy(alpha = frame.alpha),
        rect.topLeft,
        Size(rect.width, rect.height),
        style = Stroke(outlineWidth),
      )
    }
    // The number rides the card's top left corner and shrinks with it.
    val radius = minOf(markRadius, rect.height / 3f)
    drawCircle(markFill.copy(alpha = frame.alpha), radius, rect.topLeft)
    drawCircle(outline.copy(alpha = frame.alpha), radius, rect.topLeft, style = Stroke(outlineWidth * 2f / 3f))
    if (radius >= markRadius) {
      drawText(
        number,
        topLeft = rect.topLeft - Offset(number.size.width / 2f, number.size.height / 2f),
        alpha = frame.alpha,
      )
    }
  }
}

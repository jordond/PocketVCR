package com.pocketvcr.ui.hardware.deck

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.look.WideTube
import com.pocketvcr.designsystem.kit.text.Tag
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
import com.pocketvcr.resources.tape_to_tape_copy_name
import com.pocketvcr.resources.tape_to_tape_description
import com.pocketvcr.resources.tape_to_tape_play
import com.pocketvcr.resources.tape_to_tape_rec
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.hardware.cassette.Cassette
import com.pocketvcr.ui.hardware.cassette.CassetteView
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

// The run of tape between the cassettes, as a share of a cassette's width.
private const val GapShare = 0.33f
private const val CassetteHeightShare = 103f / 187f
private const val WholeAspect = 1f / (2f * CassetteHeightShare + GapShare)

// The ribbon reaches a little under each cassette, so it leaves one and enters the other.
private const val RibbonHeightShare = (GapShare + 0.04f) * WholeAspect
private const val RibbonWidthShare = 0.124f

// Shares of the ribbon's width.
private const val RibbonEdgeShare = 3f / 36f
private const val TickHeightShare = 3f / 36f
private const val TickPitchShare = 24f / 36f
private const val FrameWidthShare = 24f / 36f
private const val FrameOutlineShare = 2f / 36f
private const val TallestFrameShare = 30f / 36f

private const val Frames = 3

// A frame takes this long from one cassette to the other, and a tick crosses its pitch [Frames] times in it.
private const val RibbonLoopMillis = Frames * Motion.PushLoop

private const val RecLit = 0.55f
private const val PlayTagTiltDegrees = -4f
private const val RecTagTiltDegrees = 3f

// The copy's name is written while the first of the tape passes, and is whole from here on.
private const val NameWrittenAt = 0.6f

/**
 * Draws the tape playing in one cassette and recording onto the copy in the one under it, with a run of tape between
 * them that carries frames of [picture] down. Reads [played], the copy's progress from 0 to 1, while drawing, so a step
 * of progress does not recompose. The packs, the hubs and the copy's name, written as the first of the tape passes,
 * follow [played]. The ribbon, its frames and the REC light follow the clock: with reduced or frozen motion they are
 * still, and the packs and the name still show the progress.
 *
 * [waiting] holds the ribbon still and leaves REC unlit, for a copy that has not begun. [aspect] is the picture's
 * width over its height.
 */
@Composable
internal fun TapeToTape(
  label: String,
  sleeveColor: SleeveColor,
  played: () -> Float,
  modifier: Modifier = Modifier,
  waiting: Boolean = false,
  picture: ImageBitmap? = null,
  aspect: Float = WideTube.aspect,
) {
  val still = skipMotion() || waiting
  val blink = rememberLoopPhase(Motion.BlinkLoop, label = "TapeToTapeRec", frozenPhase = if (still) 0f else null)
  val flow = rememberLoopPhase(RibbonLoopMillis, label = "TapeToTapeRibbon", frozenPhase = if (still) 0f else null)
  val copy = stringResource(Res.string.tape_to_tape_copy_name, label)
  val description = stringResource(Res.string.tape_to_tape_description, label)
  val colors = Theme.colors
  val recFill = if (waiting) colors.surface else colors.primary

  Box(
    modifier
      .clearAndSetSemantics { contentDescription = description }
      // The shadows hang past the cassettes, so they are left room.
      .padding(end = Theme.elevation.lg, bottom = Theme.elevation.lg)
      .aspectRatio(WholeAspect),
  ) {
    Ribbon(
      flow = flow,
      picture = picture,
      aspect = aspect,
      frameOutline = colors.outline,
      modifier = Modifier.align(Alignment.Center).fillMaxWidth(RibbonWidthShare).fillMaxHeight(RibbonHeightShare),
    )
    Cassette(
      label = label,
      sleeveColor = sleeveColor,
      modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
      view = CassetteView.Top,
      played = played,
      elevation = Theme.elevation.lg,
      shadowColor = colors.primary,
    )
    Cassette(
      label = copy,
      sleeveColor = SleeveColor.Teal,
      modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
      view = CassetteView.Top,
      played = played,
      elevation = Theme.elevation.lg,
      shadowColor = colors.shadow,
      nameReveal = { played() / NameWrittenAt },
    )
    Tag(
      text = Res.string.tape_to_tape_play,
      modifier = Modifier.align(Alignment.CenterStart).offset(x = Theme.spacing.xl, y = -Theme.spacing.xs),
      tiltDegrees = PlayTagTiltDegrees,
    )
    Tag(
      text = stringResource(Res.string.tape_to_tape_rec),
      modifier = Modifier.align(Alignment.CenterEnd).offset(x = -Theme.spacing.xl, y = Theme.spacing.xs),
      color = recFill,
      tiltDegrees = RecTagTiltDegrees,
      leading = { RecLight(blink, lit = !waiting, color = colors.contentFor(recFill)) },
    )
  }
}

// Reads the blink while drawing. Unlit, it is the ring of a light that is off.
@Composable
private fun RecLight(
  blink: State<Float>,
  lit: Boolean,
  color: Color,
) {
  val shape = Theme.shapes.circle
  Box(
    Modifier
      .size(Theme.sizes.recLight)
      .graphicsLayer { alpha = if (!lit || blink.value < RecLit) 1f else 0f }
      .then(if (lit) Modifier.background(color, shape) else Modifier.border(Theme.borders.thin, color, shape)),
  )
}

@Composable
private fun Ribbon(
  flow: State<Float>,
  picture: ImageBitmap?,
  aspect: Float,
  frameOutline: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier) {
    val phase = flow.value
    val edge = size.width * RibbonEdgeShare
    drawRect(HardwareColors.tapePack)
    clipRect {
      val pitch = size.width * TickPitchShare
      val tick = size.width * TickHeightShare
      // A tick crosses its pitch once for each frame that leaves, so the ticks and the frames run at one speed.
      var y = (phase * Frames).mod(1f) * pitch - pitch
      while (y < size.height) {
        drawRect(HardwareColors.tapePackEdge, Offset(0f, y), Size(size.width, tick))
        y += pitch
      }
      val frameWidth = size.width * FrameWidthShare
      val frameHeight = (frameWidth / aspect).coerceAtMost(size.width * TallestFrameShare)
      val frame = Size(if (frameHeight * aspect < frameWidth) frameHeight * aspect else frameWidth, frameHeight)
      repeat(Frames) { index ->
        val along = (phase + index.toFloat() / Frames).mod(1f)
        val top = -frame.height + along * (size.height + frame.height)
        drawFrame(picture, Offset((size.width - frame.width) / 2f, top), frame, frameOutline)
      }
    }
    drawRect(HardwareColors.tapePackEdge, size = Size(edge, size.height))
    drawRect(HardwareColors.tapePackEdge, Offset(size.width - edge, 0f), Size(edge, size.height))
  }
}

private fun DrawScope.drawFrame(
  picture: ImageBitmap?,
  at: Offset,
  frame: Size,
  outline: Color,
) {
  // A ribbon with no room yet has no frame to cut the picture to.
  if (frame.isEmpty()) return
  if (picture == null) {
    drawRect(HardwareColors.blueScreen, at, frame)
  } else {
    // Cut to the frame about its middle, for a thumbnail that is not in the copy's shape.
    val cut = minOf(picture.width / frame.width, picture.height / frame.height)
    val from = IntSize((frame.width * cut).roundToInt(), (frame.height * cut).roundToInt())
    drawImage(
      image = picture,
      srcOffset = IntOffset((picture.width - from.width) / 2, (picture.height - from.height) / 2),
      srcSize = from,
      dstOffset = IntOffset(at.x.roundToInt(), at.y.roundToInt()),
      dstSize = IntSize(frame.width.roundToInt(), frame.height.roundToInt()),
    )
  }
  drawRect(outline, at, frame, style = Stroke(size.width * FrameOutlineShare))
}

private class PreviewTapeToTape(
  val played: Float,
  val waiting: Boolean = false,
  val aspect: Float = 16f / 9f,
)

private class TapeToTapeProvider : PreviewParameterProvider<PreviewTapeToTape> {
  override val values =
    sequenceOf(
      PreviewTapeToTape(played = 0f, waiting = true),
      PreviewTapeToTape(played = 0.2f),
      PreviewTapeToTape(played = 0.6f, aspect = 9f / 16f),
      PreviewTapeToTape(played = 1f, aspect = 1f),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TapeToTapePreview(
  @PreviewParameter(TapeToTapeProvider::class) tapes: PreviewTapeToTape,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    TapeToTape(
      label = "Lake weekend",
      sleeveColor = SleeveColor.Magenta,
      played = { tapes.played },
      modifier = Modifier.padding(Theme.spacing.lg),
      waiting = tapes.waiting,
      aspect = tapes.aspect,
    )
  }
}

// In a window wider than it is tall, the height is what it fits.
@Preview(widthDp = PreviewSizes.LandscapeWidth, heightDp = PreviewSizes.PhoneWidth)
@Composable
private fun TapeToTapeLandscapePreview() {
  PreviewTheme(ground = Ground.Night) {
    Box(contentAlignment = Alignment.Center) {
      TapeToTape(
        label = "Lake weekend",
        sleeveColor = SleeveColor.Magenta,
        played = { 0.5f },
        modifier = Modifier.padding(Theme.spacing.lg),
      )
    }
  }
}

@LargeTextPreview
@Composable
private fun TapeToTapeLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    TapeToTape(
      label = "Grandma's eightieth birthday",
      sleeveColor = SleeveColor.Magenta,
      played = { 0.5f },
      modifier = Modifier.padding(Theme.spacing.lg),
    )
  }
}

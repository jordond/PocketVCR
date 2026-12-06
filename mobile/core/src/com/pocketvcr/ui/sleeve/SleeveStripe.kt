package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.designsystem.kit.foundation.OutlineOverlay
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.designsystem.theme.fadedFill
import com.pocketvcr.ui.hardware.cassette.accent
import kotlin.math.roundToInt

private const val StickerOnSleeveScale = 0.8f
private const val FirstStickerTilt = -8f
private const val SecondStickerTilt = 7f
private const val ScanLinePitchInBorders = 2f
private const val ScanLineWidthInBorders = 0.5f

@Composable
internal fun SleeveThumbnail(
  available: Boolean,
  ink: SleeveInk?,
  stickers: List<LabelSticker>,
  content: (@Composable () -> Unit)?,
  modifier: Modifier = Modifier,
) {
  val filter = if (available) ink?.picture else MissingPicture
  Box(modifier.window()) {
    Box(
      modifier =
        Modifier
          .matchParentSize()
          .then(if (filter == null) Modifier else Modifier.graphicsLayer { colorFilter = filter }),
      propagateMinConstraints = true,
    ) {
      if (content != null) content() else BlankPicture()
    }
    OutlineOverlay(shape = RectangleShape, color = ink?.frame ?: Theme.colors.outline, width = Theme.borders.thin)
    stickers.take(LabelSticker.MostOnATape).forEachIndexed { index, sticker ->
      val first = index == 0
      LabelStickerDot(
        sticker = sticker,
        modifier =
          Modifier
            .align(if (first) Alignment.TopStart else Alignment.BottomEnd)
            .offset(
              x = if (first) -Theme.spacing.xs else Theme.spacing.xs,
              y = if (first) -Theme.spacing.xxs else Theme.spacing.xs,
            ).graphicsLayer {
              scaleX = StickerOnSleeveScale
              scaleY = StickerOnSleeveScale
              rotationZ = if (first) FirstStickerTilt else SecondStickerTilt
            },
      )
    }
  }
}

/**
 * Takes the full width and a 4:3 height, or the height given where that is shorter: the picture is cropped rather
 * than the lines under it.
 */
private fun Modifier.window(): Modifier =
  layout { measurable, constraints ->
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
    val full = (width / ThumbnailAspectRatio).roundToInt()
    val height = if (constraints.hasBoundedHeight) minOf(full, constraints.maxHeight) else full
    val window = measurable.measure(Constraints.fixed(width, height))
    layout(width, height) { window.place(0, 0) }
  }

@Composable
internal fun InkBand(
  ink: SleeveInk,
  available: Boolean,
  sleeveColor: SleeveColor,
  blocks: List<SleeveBlock>?,
) {
  Column(
    Modifier.fillMaxWidth().then(if (available) Modifier else Modifier.graphicsLayer { colorFilter = MissingPicture }),
  ) {
    PlainBand(ink.frame, Theme.borders.thin)
    Box(
      Modifier
        .fillMaxWidth()
        .height(Theme.spacing.sm)
        .then(
          if (blocks == null) {
            Modifier.drawBehind { drawSleeveBand(ink.band) }
          } else {
            Modifier.drawSleeveBlocks(
              blocks = blocks,
              paper = ink.body,
              edge = ink.frame,
              edgeWidth = Theme.borders.thin,
              missing = sleeveColor.fadedFill,
            ) { drawSleeveBand(ink.band) }
          },
        ),
    )
    PlainBand(ink.accent, Theme.spacing.sm / 2)
    PlainBand(ink.frame, Theme.borders.thin)
  }
}

@Composable
private fun BlankPicture() {
  val ground = Theme.colors.contentMuted
  val line = Theme.colors.shadow
  val border = Theme.borders.thin
  Box(
    Modifier.drawBehind {
      drawRect(ground)
      val pitch = border.toPx() * ScanLinePitchInBorders
      val width = border.toPx() * ScanLineWidthInBorders
      var y = pitch / 2
      while (y < size.height) {
        drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = width)
        y += pitch
      }
    },
  )
}

@Composable
internal fun SleeveStripe(
  sleeveColor: SleeveColor,
  available: Boolean,
  blocks: List<SleeveBlock>?,
) {
  val rule = Theme.colors.outline
  val accent = sleeveColor.accent
  Column(Modifier.fillMaxWidth()) {
    PlainBand(rule, Theme.borders.thin)
    if (blocks == null) {
      PlainBand(if (available) sleeveColor.fill else sleeveColor.fadedFill, Theme.spacing.sm)
    } else {
      Box(
        Modifier
          .fillMaxWidth()
          .height(Theme.spacing.sm)
          .drawSleeveBlocks(
            blocks = blocks,
            paper = Theme.colors.surface,
            edge = sleeveColor.fill,
            edgeWidth = Theme.borders.thin,
            missing = sleeveColor.fadedFill,
          ) { block -> drawRect((block.color ?: sleeveColor).fill) },
      )
    }
    PlainBand(if (available) accent.fill else accent.fadedFill, Theme.spacing.sm / 2)
    PlainBand(rule, Theme.borders.thin)
  }
}

@Composable
internal fun PlainBand(
  color: Color,
  height: Dp,
) {
  Box(Modifier.fillMaxWidth().height(height).background(color))
}

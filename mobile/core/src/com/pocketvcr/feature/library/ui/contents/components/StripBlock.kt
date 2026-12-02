package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.designsystem.kit.feedback.ProgressBar
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.foundation.dashedOutline
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.offsetShadow
import com.pocketvcr.feature.library.ui.ContentsSample
import com.pocketvcr.feature.library.ui.contentsState
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_block_gone
import com.pocketvcr.resources.contents_block_left_off
import com.pocketvcr.resources.contents_block_no_copy
import com.pocketvcr.resources.contents_progress
import com.pocketvcr.resources.contents_tag_stopped
import com.pocketvcr.ui.contents.ContentsEntry
import com.pocketvcr.ui.contents.RowKind
import com.pocketvcr.ui.copy.clock
import com.pocketvcr.ui.sleeve.MissingPicture
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.ceil
import kotlin.math.roundToInt

private const val MostTextScale = 1.5f
private const val GoneGlyph = "!"

/**
 * Grows the strip's fixed sizes with large text, so a block still holds its tags.
 */
@Composable
internal fun stripTextScale(): Float = LocalDensity.current.fontScale.coerceIn(1f, MostTextScale)

/**
 * Draws one video's block at [width]. A video that plays shows its colour, its number and its length over its
 * picture. One being made ready shows its copy's progress. Any other is a dashed block with a short word. A [bare]
 * block leaves its number and length off.
 */
@Composable
internal fun StripBlock(
  entry: ContentsEntry,
  picture: ImageBitmap?,
  width: Dp,
  modifier: Modifier = Modifier,
  elevation: Dp = Theme.elevation.sm,
  bare: Boolean = false,
) {
  val height = Theme.sizes.stripBlock * stripTextScale()
  when (entry.kind) {
    RowKind.Plays, RowKind.Preparing -> PictureBlock(entry, picture, modifier.size(width, height), elevation, bare)
    else -> DashedBlock(entry.kind, modifier.size(width, height))
  }
}

@Composable
private fun PictureBlock(
  entry: ContentsEntry,
  picture: ImageBitmap?,
  modifier: Modifier,
  elevation: Dp,
  bare: Boolean,
) {
  val colors = Theme.colors
  val shape = Theme.shapes.xs
  val color = entry.color
  Column(
    modifier
      .offsetShadow(elevation, shape, colors.shadow)
      .clip(shape)
      .background(colors.surface)
      .border(Theme.borders.regular, colors.outline, shape),
  ) {
    Box(Modifier.fillMaxWidth().height(Theme.sizes.stripBand).background(color?.fill ?: colors.surface))
    Separator(thickness = Theme.borders.regular)
    Box(
      Modifier
        .fillMaxWidth()
        .weight(1f)
        .background(colors.contentMuted)
        .tiledPicture(picture, MissingPicture.takeIf { !entry.plays })
        .padding(Theme.spacing.xxs),
    ) {
      if (bare) return@Box
      if (color != null && entry.number != null) NumberMark(entry.number, color)
      if (entry.plays) {
        Tag(
          text = entry.length.clock(),
          modifier = Modifier.align(Alignment.BottomEnd),
          color = colors.surface,
          style = Theme.typography.caption,
        )
      } else {
        ProgressBar(
          progress = entry.progress ?: 0f,
          modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
          contentDescription = stringResource(Res.string.contents_progress),
          thin = true,
        )
      }
    }
  }
}

/**
 * Says nothing to a screen reader: the block describes itself.
 */
@Composable
internal fun NumberMark(
  number: Int,
  color: SleeveColor,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .size(Theme.sizes.stripMark * stripTextScale())
        .background(color.fill, Theme.shapes.circle)
        .border(Theme.borders.thin, Theme.colors.outline, Theme.shapes.circle),
    contentAlignment = Alignment.Center,
  ) {
    Text(number.toString(), color = color.content, style = Theme.typography.buttonSmall, maxLines = 1)
  }
}

@Composable
private fun DashedBlock(
  kind: RowKind,
  modifier: Modifier,
) {
  val colors = Theme.colors
  val danger = kind != RowKind.Stopped
  val tone = if (danger) colors.danger else colors.content
  Column(
    modifier =
      modifier
        .background(colors.surface, Theme.shapes.xs)
        .dashedOutline(
          Theme.borders.regular,
          colors.contentMuted,
          Theme.shapes.xs,
          Theme.sizes.dashLength,
          Theme.sizes.dashGap,
        ).padding(Theme.spacing.xxs),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    if (danger) Text(GoneGlyph, color = tone, style = Theme.typography.cardTitle)
    Text(stringResource(kind.word), color = tone, style = Theme.typography.caption, maxLines = 1)
  }
}

/**
 * Marks the place a held block will take when it is let go, with the number it will play at.
 */
@Composable
internal fun StripSlot(
  number: Int?,
  width: Dp,
  modifier: Modifier = Modifier,
) {
  val colors = Theme.colors
  Box(
    modifier =
      modifier
        .size(width, Theme.sizes.stripBlock * stripTextScale())
        .background(colors.surface, Theme.shapes.xs)
        .dashedOutline(
          Theme.borders.regular,
          colors.primaryText,
          Theme.shapes.xs,
          Theme.sizes.dashLength,
          Theme.sizes.dashGap,
        ),
    contentAlignment = Alignment.Center,
  ) {
    if (number != null) Text(number.toString(), color = colors.primaryText, style = Theme.typography.title)
  }
}

internal val RowKind.word: StringResource
  get() =
    when (this) {
      RowKind.Failed -> Res.string.contents_block_left_off
      RowKind.Uncopied -> Res.string.contents_block_no_copy
      RowKind.Stopped -> Res.string.contents_tag_stopped
      else -> Res.string.contents_block_gone
    }

/**
 * Repeats the video's one picture across the block, each copy as tall as the block. A block narrower than one copy
 * shows the middle of it.
 */
private fun Modifier.tiledPicture(
  picture: ImageBitmap?,
  filter: ColorFilter?,
): Modifier =
  drawBehind {
    if (picture == null || picture.height == 0) return@drawBehind
    val tile = size.height * picture.width / picture.height
    if (tile <= 0f) return@drawBehind
    val across = IntSize(ceil(tile).toInt(), ceil(size.height).toInt())
    clipRect {
      var x = if (size.width < tile) (size.width - tile) / 2 else 0f
      while (x < size.width) {
        drawImage(picture, dstOffset = IntOffset(x.roundToInt(), 0), dstSize = across, colorFilter = filter)
        x += tile
      }
    }
  }

// One block of each kind: plays, being made ready, gone, a copy that failed, stopped, left off.
private class StripBlockProvider : PreviewParameterProvider<ContentsSample> {
  override val values =
    sequenceOf(
      ContentsSample.Several,
      ContentsSample.Preparing,
      ContentsSample.Gone,
      ContentsSample.Uncopied,
      ContentsSample.Stopped,
      ContentsSample.Failed,
    )
}

@Composable
private fun PreviewBlocks(sample: ContentsSample) {
  Row(
    modifier = Modifier.padding(Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
  ) {
    contentsState(sample).rows.takeLast(4).forEach { entry ->
      val width =
        when (entry.kind) {
          RowKind.Plays -> Theme.sizes.stripBlockPreparing
          RowKind.Preparing -> Theme.sizes.stripBlockPreparing
          else -> Theme.sizes.stripBlockNarrow
        }
      StripBlock(entry, picture = null, width = width * stripTextScale())
    }
    StripSlot(number = 2, width = Theme.sizes.stripBlockMin)
  }
}

@Preview
@Composable
private fun StripBlockPreview(
  @PreviewParameter(StripBlockProvider::class) sample: ContentsSample,
) {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewBlocks(sample) }
}

@LargeTextPreview
@Composable
private fun StripBlockLargeTextPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewBlocks(ContentsSample.Preparing) }
}

package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.button.IconButton
import com.pocketvcr.designsystem.kit.foundation.OutlineOverlay
import com.pocketvcr.designsystem.kit.holiday.SnowCap
import com.pocketvcr.designsystem.kit.text.Sticker
import com.pocketvcr.designsystem.kit.text.StickerSize
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.theme.LocalContentColor
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.designsystem.theme.offsetShadow
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_more
import com.pocketvcr.resources.cassette_tape_length
import com.pocketvcr.resources.cassette_tape_speed
import com.pocketvcr.resources.tape_missing
import com.pocketvcr.ui.drawing.BoundsProbe
import org.jetbrains.compose.resources.stringResource

private const val NameMaxLines = 2
private const val StickerTiltDegrees = 12f

@Immutable
internal sealed interface SleeveMore {
  data object None : SleeveMore

  /**
   * Draws only the glyph, on a copy of the sleeve, with nothing to press.
   */
  data object Glyph : SleeveMore

  data class Button(
    val onClick: () -> Unit,
    val modifier: Modifier,
  ) : SleeveMore
}

@Immutable
private data class TagAtBottom(
  override val spacing: Dp,
) : Arrangement.Vertical {
  override fun Density.arrange(
    totalSize: Int,
    sizes: IntArray,
    outPositions: IntArray,
  ) {
    val gap = spacing.roundToPx()
    var top = 0
    sizes.forEachIndexed { index, size ->
      outPositions[index] = top
      top += size + gap
    }
    val last = sizes.lastIndex
    if (last >= 0) outPositions[last] = maxOf(outPositions[last], totalSize - sizes[last])
  }
}

@Composable
internal fun SleeveFace(
  name: String,
  secondLine: String,
  duration: String,
  sleeveColor: SleeveColor,
  available: Boolean,
  focused: Boolean,
  sticker: String?,
  more: SleeveMore,
  style: SleeveStyle,
  stickers: List<LabelSticker>,
  blocks: List<SleeveBlock>?,
  secondLineDanger: Boolean,
  durationDanger: Boolean,
  thumbnail: (@Composable () -> Unit)?,
  modifier: Modifier = Modifier,
  onWindowBounds: ((Rect) -> Unit)? = null,
  shape: Shape = rememberSleeveShape(),
  spine: Dp = 0.dp,
  snowCap: Boolean = false,
) {
  val colors = Theme.colors
  val ink = remember(style, sleeveColor) { style.ink(sleeveColor) }
  val content = ink?.ink ?: colors.content
  val muted = ink?.mute ?: colors.contentMuted
  val probe = remember { BoundsProbe() }
  val inset = Theme.borders.regular + Theme.spacing.xs
  val gap = Theme.spacing.xxs
  val sides = Modifier.padding(horizontal = inset)

  CompositionLocalProvider(LocalContentColor provides content) {
    Box(modifier) {
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .then(
              if (onWindowBounds != null) {
                Modifier.onGloballyPositioned {
                  probe.outer = it
                  probe.bounds()?.let(onWindowBounds)
                }
              } else {
                Modifier
              },
            ).clip(shape)
            .background(ink?.body ?: colors.surface)
            .then(
              if (spine >
                0.dp
              ) {
                Modifier.drawBehind { drawWrappedSpine(spine.toPx(), colors.outline) }
              } else {
                Modifier
              },
            ).padding(start = spine)
            .padding(vertical = inset),
        verticalArrangement = remember(gap) { TagAtBottom(gap) },
      ) {
        SmallPrint(length = ink?.print ?: content, speed = muted, modifier = sides)
        // On a sleeve too small for all of it, the window gives up height before the lines under it.
        SleeveThumbnail(
          available = available,
          ink = ink,
          stickers = stickers,
          content = thumbnail,
          modifier =
            sides.weight(1f, fill = false).then(
              if (onWindowBounds != null) {
                Modifier.onGloballyPositioned {
                  probe.inner = it
                  probe.bounds()?.let(onWindowBounds)
                }
              } else {
                Modifier
              },
            ),
        )
        if (ink ==
          null
        ) {
          SleeveStripe(sleeveColor = sleeveColor, available = available, blocks = blocks.takeIf { available })
        } else {
          InkBand(ink = ink, available = available, sleeveColor = sleeveColor, blocks = blocks.takeIf { available })
        }
        Titles(
          name = name,
          secondLine = secondLine,
          muted = if (secondLineDanger && available) colors.danger else muted,
          modifier = sides,
        )
        Box(Modifier.padding(start = inset, end = if (more == SleeveMore.None) inset else Theme.sizes.touchTarget)) {
          Tag(
            text = if (available) duration else stringResource(Res.string.tape_missing),
            color = if (available && !durationDanger) colors.highlight else colors.danger,
            style = Theme.typography.caption,
          )
        }
      }
      OutlineOverlay(shape = shape, color = if (focused) colors.focusRing else colors.outline)
      if (more != SleeveMore.None) {
        val button = more as? SleeveMore.Button
        MoreButton(onClick = button?.onClick, modifier = button?.modifier ?: Modifier)
      }
      // Under the sticker, and sized by the face without adding to it.
      if (snowCap) SnowCap(Modifier.matchParentSize())
      if (sticker != null) {
        Sticker(
          text = sticker,
          modifier =
            Modifier
              .align(Alignment.TopEnd)
              .offset(x = Theme.spacing.sm, y = -Theme.spacing.sm),
          tiltDegrees = StickerTiltDegrees,
          size = StickerSize.Small,
        )
      }
    }
  }
}

@Composable
internal fun SmallPrint(
  length: Color,
  speed: Color,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().clearAndSetSemantics {},
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = Res.string.cassette_tape_length,
      modifier = Modifier.alignByBaseline(),
      color = length,
      style = Theme.typography.tag,
      maxLines = 1,
    )
    Text(
      text = Res.string.cassette_tape_speed,
      modifier = Modifier.alignByBaseline(),
      color = speed,
      style = Theme.typography.caption,
      maxLines = 1,
    )
  }
}

@Composable
private fun Titles(
  name: String,
  secondLine: String,
  muted: Color,
  modifier: Modifier = Modifier,
) {
  Column(modifier) {
    Text(
      text = name,
      style = Theme.typography.cardTitle,
      overflow = TextOverflow.Ellipsis,
      maxLines = NameMaxLines,
    )
    Text(
      text = secondLine,
      color = muted,
      style = Theme.typography.caption,
      overflow = TextOverflow.Ellipsis,
      maxLines = 1,
    )
  }
}

/**
 * Shades the strip of print that wraps round a case's spine, and draws the fold between it and the front.
 */
private fun DrawScope.drawWrappedSpine(
  width: Float,
  fold: Color,
) {
  drawRect(SpineShade, size = Size(width, size.height))
  drawRect(SpineGlint, topLeft = Offset(width * SpineGlintAt, 0f), size = Size(width * SpineGlintWidth, size.height))
  val line = width * SpineFoldWidth
  drawRect(fold, topLeft = Offset(width - line, 0f), size = Size(line, size.height))
}

private val SpineShade = Color.Black.copy(alpha = 0.14f)
private val SpineGlint = Color.White.copy(alpha = 0.18f)
private const val SpineGlintAt = 4f / 15f
private const val SpineGlintWidth = 3f / 15f
private const val SpineFoldWidth = 2f / 15f

// Without onClick it is only drawn, and is not announced.
@Composable
internal fun BoxScope.MoreButton(
  onClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  val place = modifier.align(Alignment.BottomEnd).offset(x = Theme.spacing.sm, y = Theme.spacing.sm)
  if (onClick != null) {
    IconButton(
      icon = Icons.PictureControls,
      contentDescription = stringResource(Res.string.action_more),
      onClick = onClick,
      modifier = place,
      elevation = Theme.elevation.sm,
      fill = Theme.colors.primary,
      tint = Theme.colors.onPrimary,
    )
  } else {
    val shape = Theme.shapes.circle
    Box(place.size(Theme.sizes.touchTarget).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
      Box(
        modifier =
          Modifier
            .size(Theme.sizes.controlSmall)
            .offsetShadow(Theme.elevation.sm, shape, Theme.colors.shadow)
            .background(Theme.colors.primary, shape)
            .border(Theme.borders.regular, Theme.colors.outline, shape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon = Icons.PictureControls, tint = Theme.colors.onPrimary)
      }
    }
  }
}

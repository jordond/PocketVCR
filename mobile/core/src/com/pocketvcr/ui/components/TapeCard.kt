package com.pocketvcr.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.tape_actions
import com.pocketvcr.resources.tape_missing
import com.pocketvcr.ui.kit.OutlineOverlay
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.pressIntoShadow
import com.pocketvcr.ui.kit.rememberPressProgress
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.ShadowCast
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors
import com.pocketvcr.ui.theme.fadedFill
import org.jetbrains.compose.resources.stringResource

private const val PictureAspectRatio = 4f / 3f
private const val NewTagTilt = -6f
private val Desaturate = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/**
 * A tape in the shelf's Grid view: its picture first, a band in its [sleeveColor] under
 * it, then its [name] and [secondLine]. The [duration] is a tag over the picture's bottom corner.
 * It is white, so what is on it takes the paper colours, whose muted text reads on white.
 *
 * A tape that is not [available] has its picture greyed and "Missing" in place of its length.
 * [new] is the text of a small tag on the picture's top corner. A tape of several videos has its
 * band cut into one block for each of its [blocks]. The card presses into its shadow; a tap plays
 * and [onLongClick] opens the tape's actions.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TapeCard(
  name: String,
  secondLine: String,
  duration: String,
  sleeveColor: SleeveColor,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  available: Boolean = true,
  new: String? = null,
  onLongClick: (() -> Unit)? = null,
  blocks: List<SleeveBlock>? = null,
  secondLineDanger: Boolean = false,
  durationDanger: Boolean = false,
  thumbnail: (@Composable () -> Unit)? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val focused by interactionSource.collectIsFocusedAsState()
  val press = rememberPressProgress(interactionSource)
  val shape = Theme.shapes.sm
  val outline = Theme.colors.outline
  val focusRing = Theme.colors.focusRing

  CompositionLocalProvider(LocalColors provides Ground.Paper.colors) {
    val colors = Theme.colors
    Box(
      modifier =
        modifier
          .pressIntoShadow(
            progress = press,
            elevation = Theme.elevation.sm,
            shape = shape,
            shadowColor = colors.shadow,
            cast = ShadowCast.Diagonal,
          ).combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onLongClickLabel = stringResource(Res.string.tape_actions),
            onLongClick = onLongClick,
            onClick = onClick,
          ),
    ) {
      Column(Modifier.fillMaxWidth().clip(shape).background(colors.surface)) {
        Picture(
          available = available,
          duration = if (available) duration else stringResource(Res.string.tape_missing),
          durationDanger = durationDanger || !available,
          content = thumbnail,
        )
        Band(sleeveColor = sleeveColor, available = available, blocks = blocks.takeIf { available })
        Column(
          Modifier.fillMaxWidth().padding(
            start = Theme.spacing.xs,
            end = Theme.spacing.xs,
            top = Theme.spacing.xs,
            bottom = Theme.spacing.xs,
          ),
        ) {
          Text(name, style = Theme.typography.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text(
            secondLine,
            color = if (secondLineDanger && available) colors.danger else colors.contentMuted,
            style = Theme.typography.caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      OutlineOverlay(shape = shape, color = if (focused) focusRing else outline)
      if (new != null) {
        Tag(
          text = new,
          modifier = Modifier.align(Alignment.TopStart).padding(Theme.spacing.xxs),
          tiltDegrees = NewTagTilt,
        )
      }
    }
  }
}

/** The 4:3 picture, greyed for a missing tape, with the length on its bottom corner. */
@Composable
private fun Picture(
  available: Boolean,
  duration: String,
  durationDanger: Boolean,
  content: (@Composable () -> Unit)?,
) {
  Box(Modifier.fillMaxWidth().aspectRatio(PictureAspectRatio)) {
    Box(
      modifier =
        Modifier
          .matchParentSize()
          .then(if (available) Modifier else Modifier.graphicsLayer { colorFilter = Desaturate }),
      propagateMinConstraints = true,
    ) {
      if (content != null) content() else Box(Modifier.background(Theme.colors.contentMuted))
    }
    Tag(
      text = duration,
      modifier = Modifier.align(Alignment.BottomEnd).padding(Theme.spacing.xxs),
      color = if (durationDanger) Theme.colors.danger else Theme.colors.highlight,
      style = Theme.typography.caption,
    )
  }
}

/** A rule and a band in the sleeve colour, cut into blocks for a tape of several videos. */
@Composable
private fun Band(
  sleeveColor: SleeveColor,
  available: Boolean,
  blocks: List<SleeveBlock>?,
) {
  val rule = Theme.colors.outline
  val fill = if (available) sleeveColor.fill else sleeveColor.fadedFill
  Box(Modifier.fillMaxWidth().height(Theme.borders.regular).background(rule))
  Box(
    Modifier
      .fillMaxWidth()
      .height(Theme.sizes.cardBand)
      .then(
        if (blocks == null) {
          Modifier.background(fill)
        } else {
          Modifier.drawSleeveBlocks(
            blocks = blocks,
            gap = Theme.sizes.sleeveBlockGap,
            paper = Theme.colors.surface,
            edge = sleeveColor.fill,
            edgeWidth = Theme.borders.thin,
            missing = sleeveColor.fadedFill,
          ) { drawRect(sleeveColor.fill) }
        },
      ),
  )
}

private class PreviewCard(
  val name: String,
  val sleeveColor: SleeveColor,
  val available: Boolean = true,
  val new: String? = null,
  val blocks: List<SleeveBlock>? = null,
)

private class TapeCardProvider : PreviewParameterProvider<PreviewCard> {
  override val values =
    sequenceOf(
      PreviewCard(name = "Lake weekend", sleeveColor = SleeveColor.Magenta, new = "New"),
      PreviewCard(name = "Grandma and grandpa anniversary", sleeveColor = SleeveColor.Teal),
      PreviewCard(name = "Mar 2, 2023", sleeveColor = SleeveColor.Yellow, available = false),
      PreviewCard(
        name = "Road trip",
        sleeveColor = SleeveColor.InkSoft,
        blocks = listOf(SleeveBlock.Ready, SleeveBlock.NotReady, SleeveBlock.Missing),
      ),
    )
}

@Preview(widthDp = 160)
@Composable
private fun TapeCardPreview(
  @PreviewParameter(TapeCardProvider::class) card: PreviewCard,
) {
  Theme {
    Row(
      Modifier.background(Ground.Aisle.colors.ground).padding(Theme.spacing.md),
      horizontalArrangement = Arrangement.Center,
    ) {
      TapeCard(
        name = card.name,
        secondLine = "Aug 14, 2024",
        duration = "12 min",
        sleeveColor = card.sleeveColor,
        onClick = {},
        modifier = Modifier.width(Theme.sizes.shelfCellMin),
        available = card.available,
        new = card.new,
        blocks = card.blocks,
        thumbnail = { BlueScreen() },
      )
    }
  }
}

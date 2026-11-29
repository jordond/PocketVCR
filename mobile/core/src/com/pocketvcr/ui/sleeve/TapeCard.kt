package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.foundation.OutlineOverlay
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.kit.foundation.pressIntoShadow
import com.pocketvcr.designsystem.kit.foundation.pressablePrint
import com.pocketvcr.designsystem.kit.foundation.rememberPressProgress
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.ShadowCast
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.designsystem.theme.fadedFill
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.tape_actions
import com.pocketvcr.resources.tape_missing
import com.pocketvcr.ui.hardware.television.BlueScreen
import org.jetbrains.compose.resources.stringResource

private const val PictureAspectRatio = 4f / 3f
private const val NewTagTilt = -6f

/**
 * Takes the paper colours, as the card is white and their muted text reads on it. A tape that is not [available] has
 * its picture greyed and "Missing" in place of its length. [new] is the text of a tag on the picture's top corner.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TapeCard(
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

  ProvideGround(Ground.Paper) {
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
          ).pressablePrint(
            interactionSource = interactionSource,
            onClick = onClick,
            onLongClick = onLongClick,
            onLongClickLabel = stringResource(Res.string.tape_actions),
          ),
    ) {
      Column(Modifier.fillMaxWidth().clip(shape).background(colors.surface)) {
        Picture(
          available = available,
          duration = if (available) duration else stringResource(Res.string.tape_missing),
          durationDanger = durationDanger || !available,
          content = thumbnail,
        )
        CardBand(sleeveColor = sleeveColor, available = available, blocks = blocks.takeIf { available })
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
          .then(if (available) Modifier else Modifier.graphicsLayer { colorFilter = MissingPicture }),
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

@Composable
private fun CardBand(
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

private class PreviewTapeCard(
  val name: String,
  val sleeveColor: SleeveColor,
  val available: Boolean = true,
  val new: String? = null,
  val blocks: List<SleeveBlock>? = null,
)

private class TapeCardProvider : PreviewParameterProvider<PreviewTapeCard> {
  override val values =
    sequenceOf(
      PreviewTapeCard(name = "Lake weekend", sleeveColor = SleeveColor.Magenta, new = "New"),
      PreviewTapeCard(name = "Grandma and grandpa anniversary", sleeveColor = SleeveColor.Teal),
      PreviewTapeCard(name = "Mar 2, 2023", sleeveColor = SleeveColor.Yellow, available = false),
      PreviewTapeCard(
        name = "Road trip",
        sleeveColor = SleeveColor.InkSoft,
        blocks = listOf(SleeveBlock.Ready, SleeveBlock.NotReady, SleeveBlock.Missing),
      ),
    )
}

@Composable
private fun TapeCardSample(card: PreviewTapeCard) {
  TapeCard(
    name = card.name,
    secondLine = "Aug 14, 2024",
    duration = "12 min",
    sleeveColor = card.sleeveColor,
    onClick = {},
    modifier = Modifier.padding(Theme.spacing.md).width(Theme.sizes.shelfCellMin),
    available = card.available,
    new = card.new,
    blocks = card.blocks,
    thumbnail = { BlueScreen() },
  )
}

@Preview
@Composable
private fun TapeCardPreview(
  @PreviewParameter(TapeCardProvider::class) card: PreviewTapeCard,
) {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { TapeCardSample(card) }
}

@LargeTextPreview
@Composable
private fun TapeCardLargeTextPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    TapeCardSample(PreviewTapeCard(name = "Grandma and grandpa anniversary", sleeveColor = SleeveColor.Teal))
  }
}

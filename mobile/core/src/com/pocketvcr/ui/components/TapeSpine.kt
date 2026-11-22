package com.pocketvcr.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.shelf_spine_description
import com.pocketvcr.resources.tape_actions
import com.pocketvcr.resources.tape_missing
import com.pocketvcr.ui.kit.OutlineOverlay
import com.pocketvcr.ui.kit.Sticker
import com.pocketvcr.ui.kit.StickerSize
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.rememberPressProgress
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors
import com.pocketvcr.ui.theme.fadedFill
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val StickerTiltDegrees = -10f
private const val QuarterTurn = 90f

/**
 * The most a spine's text grows with the system's text size. A spine is a fixed size, and its name
 * would ellipsize to nothing past this; the full name is still announced and shown on the sleeve.
 */
private const val MaxSpineTextScale = 1.3f

/**
 * A tape standing in the wooden case of the shelf's Shelf view, spine out. A band in its
 * [sleeveColor] over a line in its accent at the top, the [name] down the middle reading top to
 * bottom, and the [duration] in short at the foot. It stands on a shadow in the case's shade to
 * its right, into which it presses. A tape of several videos has its band cut into one block for
 * each of its [blocks].
 *
 * A tape that is not [available] has lost its colour, its name is muted and a danger dot stands in
 * place of its length. [sticker] is the text of a sticker over its top, which pops in when it
 * appears. A tap goes to [onClick] and a long press to [onLongClick]. It is announced as its name
 * and its length.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TapeSpine(
  name: String,
  duration: String,
  sleeveColor: SleeveColor,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  available: Boolean = true,
  sticker: String? = null,
  onLongClick: (() -> Unit)? = null,
  blocks: List<SleeveBlock>? = null,
  durationDanger: Boolean = false,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val focused by interactionSource.collectIsFocusedAsState()
  val press = rememberPressProgress(interactionSource)
  val shape = Theme.shapes.xs
  val shadow = Theme.elevation.sm
  val missing = stringResource(Res.string.tape_missing)
  val description = stringResource(Res.string.shelf_spine_description, name, if (available) duration else missing)

  val density = LocalDensity.current
  val spineDensity =
    remember(density) { Density(density.density, density.fontScale.coerceAtMost(MaxSpineTextScale)) }
  CompositionLocalProvider(LocalColors provides Ground.Paper.colors, LocalDensity provides spineDensity) {
    val colors = Theme.colors
    Box(
      modifier
        .size(Theme.sizes.spine)
        .combinedClickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onLongClickLabel = stringResource(Res.string.tape_actions),
          onLongClick = onLongClick,
          onClick = onClick,
        ).clearAndSetSemantics {
          contentDescription = description
          role = Role.Button
        },
    ) {
      Box(
        Modifier
          .fillMaxSize()
          .drawBehind {
            // The shade the spine casts on the back panel, to its right only: it stands on the plank.
            val cast = shadow.toPx() * (1f - press.value)
            drawRect(HardwareColors.woodShade, topLeft = Offset(size.width, 0f), size = size.copy(width = cast))
          }.graphicsLayer { translationX = shadow.toPx() * press.value },
      ) {
        Column(Modifier.fillMaxSize().clip(shape).background(colors.surface)) {
          Band(sleeveColor, available, blocks.takeIf { available })
          Box(
            Modifier
              .weight(1f)
              .fillMaxWidth()
              .padding(top = Theme.spacing.xs, bottom = Theme.spacing.xxs),
            contentAlignment = Alignment.TopCenter,
          ) {
            Text(
              text = name,
              modifier = Modifier.downwards(),
              color = if (available) colors.content else colors.contentMuted,
              style = Theme.typography.tag,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Foot(duration, available, durationDanger)
        }
        OutlineOverlay(
          shape = shape,
          color = if (focused) colors.focusRing else colors.outline,
          width = Theme.borders.thin,
        )
      }
      if (sticker != null) {
        // Wider than the spine, so it stands out past both its sides, centred over it.
        Sticker(
          text = sticker,
          modifier =
            Modifier
              .requiredSize(Theme.sizes.spineSticker)
              .offset(y = -Theme.spacing.md),
          tiltDegrees = StickerTiltDegrees,
          size = StickerSize.Small,
        )
      }
    }
  }
}

/** The sleeve colour over a line in its accent, and a rule under them. */
@Composable
private fun Band(
  sleeveColor: SleeveColor,
  available: Boolean,
  blocks: List<SleeveBlock>?,
) {
  val accent = sleeveColor.accent
  Box(
    Modifier
      .fillMaxWidth()
      .height(Theme.sizes.spineBand)
      .then(
        if (blocks == null) {
          Modifier.background(if (available) sleeveColor.fill else sleeveColor.fadedFill)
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
  Box(
    Modifier
      .fillMaxWidth()
      .height(Theme.borders.regular)
      .background(if (available) accent.fill else accent.fadedFill),
  )
}

/** The length in short, or a danger dot for a missing tape. */
@Composable
private fun Foot(
  duration: String,
  available: Boolean,
  durationDanger: Boolean,
) {
  Row(
    Modifier.fillMaxWidth().padding(bottom = Theme.spacing.xxs),
    horizontalArrangement = Arrangement.Center,
  ) {
    if (available) {
      Text(
        text = duration,
        color = if (durationDanger) Theme.colors.danger else Theme.colors.contentMuted,
        style = Theme.typography.caption,
        textAlign = TextAlign.Center,
        maxLines = 1,
      )
    } else {
      Box(
        Modifier
          .padding(vertical = Theme.spacing.xxs)
          .size(Theme.spacing.xs)
          .background(Theme.colors.danger, Theme.shapes.circle),
      )
    }
  }
}

/**
 * Lays the text out along the height it is given and turns it a quarter clockwise, so it reads top
 * to bottom as a spine's does.
 */
internal fun Modifier.downwards(): Modifier =
  layout { measurable, constraints ->
    val placeable =
      measurable.measure(
        Constraints(maxWidth = constraints.maxHeight, maxHeight = constraints.maxWidth),
      )
    layout(placeable.height, placeable.width) {
      placeable.placeWithLayer(
        x = ((placeable.height - placeable.width) / 2f).roundToInt(),
        y = ((placeable.width - placeable.height) / 2f).roundToInt(),
      ) { rotationZ = QuarterTurn }
    }
  }

@Preview
@Composable
private fun TapeSpinePreview() {
  Theme {
    Row(
      Modifier.background(HardwareColors.woodBack).padding(Theme.spacing.md),
      horizontalArrangement = Arrangement.spacedBy(Theme.sizes.spineGap),
    ) {
      TapeSpine("Lake weekend", "12m", SleeveColor.Magenta, onClick = {}, sticker = "New")
      TapeSpine("Grandma and grandpa's anniversary", "41m", SleeveColor.Teal, onClick = {})
      TapeSpine("First snow", "4m", SleeveColor.Yellow, onClick = {}, available = false)
      TapeSpine(
        "Road trip",
        "27m",
        SleeveColor.InkSoft,
        onClick = {},
        blocks = listOf(SleeveBlock.Ready, SleeveBlock.NotReady, SleeveBlock.Missing),
      )
    }
  }
}

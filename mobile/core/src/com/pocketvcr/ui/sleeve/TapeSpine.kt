package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import com.pocketvcr.designsystem.kit.foundation.OutlineOverlay
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.kit.foundation.pressablePrint
import com.pocketvcr.designsystem.kit.foundation.rememberPressProgress
import com.pocketvcr.designsystem.kit.text.Sticker
import com.pocketvcr.designsystem.kit.text.StickerSize
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.designsystem.theme.fadedFill
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.shelf_spine_description
import com.pocketvcr.resources.tape_actions
import com.pocketvcr.resources.tape_missing
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.hardware.cassette.accent
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val StickerTiltDegrees = -10f
private const val QuarterTurn = 90f

// A spine is a fixed size, so past this scale its name would ellipsize to nothing. The sleeve shows it in full.
private const val MaxSpineTextScale = 1.3f

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TapeSpine(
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
  ProvideGround(Ground.Paper) {
    CompositionLocalProvider(LocalDensity provides spineDensity) {
      val colors = Theme.colors
      Box(
        modifier
          .size(Theme.sizes.spine)
          .pressablePrint(
            interactionSource = interactionSource,
            onClick = onClick,
            onLongClick = onLongClick,
            onLongClickLabel = stringResource(Res.string.tape_actions),
          ).clearAndSetSemantics {
            contentDescription = description
            role = Role.Button
          },
      ) {
        Box(
          Modifier
            .fillMaxSize()
            .drawBehind {
              // To its right only: it stands on the plank.
              val cast = shadow.toPx() * (1f - press.value)
              drawRect(HardwareColors.woodShade, topLeft = Offset(size.width, 0f), size = size.copy(width = cast))
            }.graphicsLayer { translationX = shadow.toPx() * press.value },
        ) {
          Column(Modifier.fillMaxSize().clip(shape).background(colors.surface)) {
            SpineBand(sleeveColor, available, blocks.takeIf { available })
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
}

@Composable
private fun SpineBand(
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

@Composable
private fun TapeSpineSamples() {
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
      durationDanger = true,
    )
  }
}

@Preview
@Composable
private fun TapeSpinePreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { TapeSpineSamples() }
}

@LargeTextPreview
@Composable
private fun TapeSpineLargeTextPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { TapeSpineSamples() }
}

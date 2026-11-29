package com.pocketvcr.ui.store

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.foundation.rememberPrintDensity
import com.pocketvcr.designsystem.kit.text.FittedText
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Palette
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.ui.copy.bundleTitle
import com.pocketvcr.ui.copy.title
import com.pocketvcr.ui.hardware.cassette.stripeAccent
import com.pocketvcr.ui.hardware.squared
import com.pocketvcr.ui.sleeve.downwards
import org.jetbrains.compose.resources.stringResource

internal const val PackBoxAspect = 3f / 4f

private const val SpineShare = 0.16f
private const val LabelLines = 2

// A box is a fixed size, so past this scale a long name would not fit the smallest box's label band at all.
private const val MaxBoxTextScale = 1.15f

/**
 * Leaves its foot open for the shelf's plank to close, and travels onto its shade as [press] goes to one. It announces
 * its name once, from the band: what holds it as decoration clears that. [sticker] may hang past the box's corner.
 * Leave `Theme.elevation.sm` past its right edge for the shade.
 */
@Composable
internal fun PackBox(
  pack: Pack,
  modifier: Modifier = Modifier,
  press: State<Float>? = null,
  sticker: (@Composable BoxScope.() -> Unit)? = null,
) {
  val name = stringResource(pack.title)
  val thumb = pack.thumb
  StandingBox(spine = name, modifier = modifier, press = press, sticker = sticker) {
    Canvas(Modifier.weight(1f).fillMaxWidth()) {
      drawRect(thumb.ground)
      val side = minOf(size.width, size.height)
      translate((size.width - side) / 2f, (size.height - side) / 2f) {
        packThumbArt(pack.kind, thumb, side / PackThumbGrid)
      }
    }
    Separator(thickness = Theme.borders.regular)
    Box(
      Modifier
        .fillMaxWidth()
        .height(Theme.sizes.packBoxLabel)
        .background(Theme.colors.surface)
        .padding(horizontal = Theme.spacing.xxs, vertical = Theme.spacing.xxs),
      contentAlignment = Alignment.CenterStart,
    ) {
      FittedText(
        text = name,
        style = Theme.typography.tag,
        textAlign = TextAlign.Start,
        maxLines = LabelLines,
      )
    }
  }
}

@Composable
internal fun BundleBox(
  title: String,
  color: Color,
  modifier: Modifier = Modifier,
  press: State<Float>? = null,
) {
  StandingBox(spine = title, modifier = modifier, press = press, sticker = null) {
    Box(
      Modifier
        .weight(1f)
        .fillMaxWidth()
        .background(Theme.colors.surface)
        .padding(Theme.spacing.xs),
      contentAlignment = Alignment.Center,
    ) {
      FittedText(
        text = title,
        modifier = Modifier.fillMaxSize(),
        color = Theme.colors.primaryText,
        style = Theme.typography.cardTitle,
      )
    }
    Separator(thickness = Theme.borders.regular)
    val accent = SleeveColor.entries.firstOrNull { it.fill == color }?.stripeAccent ?: Theme.colors.highlight
    Separator(color = accent, thickness = Theme.sizes.groupAccent)
    Box(Modifier.fillMaxWidth().height(Theme.sizes.packBoxLabel - Theme.sizes.groupAccent).background(color))
  }
}

@Composable
private fun StandingBox(
  spine: String,
  modifier: Modifier,
  press: State<Float>?,
  sticker: (@Composable BoxScope.() -> Unit)?,
  front: @Composable ColumnScope.() -> Unit,
) {
  val shape = Theme.shapes.xs.squared(top = false)
  val shade = Theme.elevation.sm
  val border = Theme.borders.regular
  val shadow = Theme.colors.shadow
  val outline = Theme.colors.outline
  val printDensity = rememberPrintDensity(MaxBoxTextScale)
  Box(modifier.aspectRatio(PackBoxAspect)) {
    ProvideGround(Ground.Paper) {
      CompositionLocalProvider(LocalDensity provides printDensity) {
        Row(
          Modifier
            .fillMaxSize()
            .drawBehind {
              // To its right only: it stands on the plank.
              val cast = shade.toPx() * (1f - (press?.value ?: 0f))
              drawRect(shadow, topLeft = Offset(size.width, 0f), size = size.copy(width = cast))
            }.graphicsLayer { translationX = shade.toPx() * (press?.value ?: 0f) }
            .clip(shape)
            // The ink left showing round the top and sides is the outline. The foot stays open.
            .background(outline)
            .padding(start = border, top = border, end = border),
        ) {
          Box(
            Modifier
              .fillMaxHeight()
              .weight(SpineShare)
              .background(outline)
              .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
          ) {
            FittedText(
              text = spine,
              modifier = Modifier.downwards().padding(horizontal = Theme.spacing.xs),
              color = Theme.colors.ground,
              style = Theme.typography.stickerSmall,
              maxLines = 1,
            )
          }
          Box(Modifier.fillMaxHeight().width(Theme.borders.thin).background(Palette.inkDeep))
          Column(Modifier.fillMaxHeight().weight(1f - SpineShare), content = front)
        }
      }
    }
    sticker?.invoke(this)
  }
}

private class PackBoxProvider : PreviewParameterProvider<Pack> {
  override val values = Pack.entries.asSequence()
}

@Preview
@Composable
private fun PackBoxPreview(
  @PreviewParameter(PackBoxProvider::class) pack: Pack,
) {
  PreviewTheme(ground = Ground.Till, fillWindow = false) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      verticalAlignment = Alignment.Bottom,
    ) {
      PackBox(pack, Modifier.width(Theme.sizes.packBoxFloor))
      PackBox(pack, Modifier.width(Theme.sizes.packBoxSlotMin))
    }
  }
}

@LargeTextPreview
@Composable
private fun PackBoxLargeTextPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      verticalAlignment = Alignment.Bottom,
    ) {
      PackBox(Pack.Camcorder, Modifier.width(Theme.sizes.packBoxFloor))
      BundleBox("Every sleeve pack", PackKind.Sleeves.artColor, Modifier.width(Theme.sizes.packBoxFloor))
    }
  }
}

private class BundleBoxProvider : PreviewParameterProvider<PackKind> {
  override val values = PackKind.entries.asSequence()
}

@Preview
@Composable
private fun BundleBoxPreview(
  @PreviewParameter(BundleBoxProvider::class) kind: PackKind,
) {
  PreviewTheme(ground = Ground.Till, fillWindow = false) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      verticalAlignment = Alignment.Bottom,
    ) {
      BundleBox(stringResource(kind.bundleTitle), kind.artColor, Modifier.width(Theme.sizes.packBoxFloor))
      BundleBox(stringResource(kind.bundleTitle), kind.artColor, Modifier.width(Theme.sizes.packBoxSlotMin))
    }
  }
}

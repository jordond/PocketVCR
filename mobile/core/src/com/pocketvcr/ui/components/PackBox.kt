package com.pocketvcr.ui.components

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
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.ui.kit.FittedText
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.rememberPrintDensity
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.Palette
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors
import org.jetbrains.compose.resources.stringResource

/** A box is three wide to four tall. */
internal const val PackBoxAspect = 3f / 4f

/** How much of a box's width its spine takes. */
private const val SpineShare = 0.16f
private const val LabelLines = 2

/**
 * The most a box's print grows with the system's text size. A box is a fixed size, and past this
 * a long name would not fit the label band of the smallest box however far it is shrunk.
 */
private const val MaxBoxTextScale = 1.15f

/**
 * A pack as the box it is sold in: an ink spine with its name turned a quarter, a front in
 * the colour of its thumbnail with the thumbnail's picture, and a white band at the foot with its
 * name. It takes the width it is given and is three wide to four tall.
 *
 * It stands on a shelf, so it has no line along its foot, where the shelf's plank closes it, and
 * it casts a shade to its right, [Theme.elevation].sm wide, onto which it travels as [press] goes
 * to one. It announces its name once, from the band; what holds it as decoration clears that.
 * [sticker] is laid over the box and may hang past its corner.
 */
@Composable
fun PackBox(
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

/**
 * A kind's bundle as a boxed set: a box the size of a pack's, white, with the bundle's
 * [title] on its front and a band in the kind's [color] at its foot. It stands, casts its shade
 * and presses as a [PackBox] does, and announces its title once.
 */
@Composable
fun BundleBox(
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

/** The box both are: the spine, the outline open at the foot, the shade and the press. */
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
    // A box is white and ink whatever ground it stands on, so its print takes the paper colours.
    CompositionLocalProvider(LocalColors provides Ground.Paper.colors, LocalDensity provides printDensity) {
      Row(
        Modifier
          .fillMaxSize()
          .drawBehind {
            // The shade the box casts on the back panel, to its right only: it stands on the plank.
            val cast = shade.toPx() * (1f - (press?.value ?: 0f))
            drawRect(shadow, topLeft = Offset(size.width, 0f), size = size.copy(width = cast))
          }.graphicsLayer { translationX = shade.toPx() * (press?.value ?: 0f) }
          .clip(shape)
          // The outline is the ink left showing round the top and the sides; the foot is open.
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
  Theme {
    Ground(Ground.Till) {
      Row(
        Modifier.padding(Theme.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
        verticalAlignment = Alignment.Bottom,
      ) {
        PackBox(pack, Modifier.width(Theme.sizes.packBoxFloor))
        PackBox(pack, Modifier.width(Theme.sizes.packBoxSlotMin))
      }
    }
  }
}

@Preview(fontScale = 2f)
@Composable
private fun PackBoxLargeTextPreview() {
  Theme {
    Ground(Ground.Till) {
      Row(
        Modifier.padding(Theme.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
        verticalAlignment = Alignment.Bottom,
      ) {
        PackBox(Pack.Camcorder, Modifier.width(Theme.sizes.packBoxFloor))
        BundleBox("Every sleeve pack", PackKind.Sleeves.artColor, Modifier.width(Theme.sizes.packBoxFloor))
      }
    }
  }
}

@Preview
@Composable
private fun BundleBoxPreview() {
  Theme {
    Ground(Ground.Till) {
      Row(
        Modifier.padding(Theme.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
        verticalAlignment = Alignment.Bottom,
      ) {
        BundleBox("Every deck", PackKind.Decks.artColor, Modifier.width(Theme.sizes.packBoxSlotMin))
        BundleBox("Every sleeve pack", PackKind.Sleeves.artColor, Modifier.width(Theme.sizes.packBoxSlotMin))
      }
    }
  }
}

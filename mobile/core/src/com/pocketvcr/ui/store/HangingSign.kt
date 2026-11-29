package com.pocketvcr.ui.store

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.foundation.pressableShadow
import com.pocketvcr.designsystem.kit.text.FittedText
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.hardware.cassette.stripeAccent

private const val TitleLines = 2

/**
 * Takes a sleeve's text colour and accent when [color] is a sleeve's. With [title] it is its screen's title: the name
 * alone, large, centred and announced as a heading. The panel travels onto its shadow as [press] goes to one, and the
 * cords stay where they hang. Leave `Theme.elevation.md` past its right edge and under it for the shadow.
 */
@Composable
internal fun HangingSign(
  name: String,
  count: String?,
  color: Color,
  modifier: Modifier = Modifier,
  title: Boolean = false,
  press: State<Float>? = null,
) {
  val sleeve = SleeveColor.entries.firstOrNull { it.fill == color }
  val content = sleeve?.content ?: Theme.colors.contentFor(color)
  val accent = sleeve?.stripeAccent ?: Theme.colors.highlight
  val shape = Theme.shapes.sm
  val elevation = Theme.elevation.md
  val shadow = Theme.colors.shadow
  Column(modifier) {
    HangingCords()
    Column(
      Modifier
        .fillMaxWidth()
        .pressableShadow(press, elevation, shape, shadow)
        .clip(shape)
        .background(color)
        .border(Theme.borders.regular, Theme.colors.outline, shape),
    ) {
      if (title) {
        FittedText(
          text = name,
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.sm)
              .semantics { heading() },
          color = content,
          style = Theme.typography.screenTitle,
          maxLines = TitleLines,
        )
      } else {
        Row(
          Modifier.padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.xs),
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(Modifier.weight(1f)) {
            FittedText(
              text = name,
              color = content,
              style = Theme.typography.title,
              textAlign = TextAlign.Start,
              maxLines = 1,
            )
            if (count != null) Text(count, color = content, style = Theme.typography.caption)
          }
          Icon(Icons.Chevron, tint = content, size = Theme.sizes.iconSmall)
        }
      }
      Separator(thickness = Theme.borders.regular)
      Separator(color = accent, thickness = Theme.sizes.groupAccent)
      // The outline covers the accent's lower edge, so the line under it keeps its height.
      Separator(color = accent, thickness = Theme.borders.regular)
    }
  }
}

@Composable
internal fun HangingCords(
  modifier: Modifier = Modifier,
  chain: Boolean = false,
) {
  val color = Theme.colors.outline
  val width = Theme.borders.regular
  val inset = Theme.sizes.signCordInset
  val link = Theme.sizes.dashLength
  val linkGap = Theme.borders.thin
  Canvas(modifier.fillMaxWidth().height(Theme.sizes.signCord).clearAndSetSemantics {}) {
    val side = inset.toPx().coerceAtMost(size.width / 4f)
    val links = if (chain) PathEffect.dashPathEffect(floatArrayOf(link.toPx(), linkGap.toPx())) else null
    listOf(side, size.width - side).forEach { x ->
      drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = width.toPx(), pathEffect = links)
    }
  }
}

private class HangingSignProvider : PreviewParameterProvider<PackKind> {
  override val values = PackKind.entries.asSequence()
}

@Composable
private fun HangingSignSamples(
  name: String,
  count: String,
  kind: PackKind,
) {
  Column(
    Modifier.padding(Theme.spacing.md).padding(end = Theme.elevation.md),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
  ) {
    HangingSign(name, count, kind.artColor)
    HangingSign(name, count = null, color = kind.artColor, title = true)
    HangingCords(chain = true)
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun HangingSignPreview(
  @PreviewParameter(HangingSignProvider::class) kind: PackKind,
) {
  PreviewTheme(ground = Ground.Till, fillWindow = false) { HangingSignSamples(kind.name, "4 packs", kind) }
}

@LargeTextPreview
@Preview(
  name = "Large text, small phone",
  widthDp = PreviewSizes.PhoneSmallWidth,
  fontScale = PreviewSizes.LargeFontScale,
)
@Composable
private fun HangingSignLargeTextPreview() {
  PreviewTheme(ground = Ground.Till, fontScale = PreviewSizes.LargeFontScale, fillWindow = false) {
    HangingSignSamples("Formats", "2 of 4 yours", PackKind.Formats)
  }
}

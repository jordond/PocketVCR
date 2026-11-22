package com.pocketvcr.ui.components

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
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.FittedText
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.pressIntoShadow
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.ShadowCast
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.offsetShadow

private const val TitleLines = 2

/**
 * A sign hung in the shop: a panel in [color] on two cords, with the [name] in the display
 * face and the [count] under it, over an ink rule and a line in the colour's accent. It is not
 * tilted. A [color] that is a sleeve's takes that sleeve's text colour and accent.
 *
 * Over an aisle it names the aisle, with a chevron at its end, since the aisle is a button. With
 * [title] it is the title of its screen: the name alone, large, centred and announced as a
 * heading. The panel throws [Theme.elevation].md of shadow, onto which it travels as [press] goes
 * to one; the cords stay where they hang.
 */
@Composable
fun HangingSign(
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
        .then(
          if (press != null) {
            Modifier.pressIntoShadow(press, elevation, shape, shadow, ShadowCast.Diagonal)
          } else {
            Modifier.offsetShadow(elevation, shape, shadow)
          },
        ).clip(shape)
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

/**
 * The two cords a sign hangs by, or the two chains with [chain], as wide as what hangs from them.
 * They are print: they say nothing.
 */
@Composable
fun HangingCords(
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

private class SignKindProvider : PreviewParameterProvider<PackKind> {
  override val values = PackKind.entries.asSequence()
}

@Preview(widthDp = 390)
@Composable
private fun HangingSignPreview(
  @PreviewParameter(SignKindProvider::class) kind: PackKind,
) {
  Theme {
    Ground(Ground.Till) {
      Column(
        Modifier.padding(Theme.spacing.md).padding(end = Theme.elevation.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      ) {
        HangingSign(kind.name, "4 packs", kind.artColor)
        HangingSign(kind.name, count = null, color = kind.artColor, title = true)
        HangingCords(chain = true)
      }
    }
  }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun HangingSignLargeTextPreview() {
  Theme {
    Ground(Ground.Till) {
      Column(
        Modifier.padding(Theme.spacing.md).padding(end = Theme.elevation.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      ) {
        HangingSign("Formats", "2 of 4 yours", PackKind.Formats.artColor)
        HangingSign("Formats", count = null, color = PackKind.Formats.artColor, title = true)
      }
    }
  }
}

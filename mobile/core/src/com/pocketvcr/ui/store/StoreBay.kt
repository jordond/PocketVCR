package com.pocketvcr.ui.store

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.kit.foundation.pressableShadow
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors

/**
 * Cuts [content] off at the panel's edge; the content brings its own padding. The bay has no semantics of its own:
 * what stands in it keeps its own. Leave `Theme.elevation.md` past its right edge and under it for the shadow.
 */
@Composable
internal fun StoreBay(
  modifier: Modifier = Modifier,
  press: State<Float>? = null,
  content: @Composable () -> Unit,
) {
  val shape = Theme.shapes.sm
  ProvideGround(Ground.Paper) {
    Box(
      modifier
        .pressableShadow(press, Theme.elevation.md, shape, Theme.colors.shadow)
        .clip(shape)
        .background(Ground.Paper.colors.ground)
        // Drawn over the content, so what runs to the panel's edge goes behind it.
        .border(Theme.borders.regular, Theme.colors.outline, shape),
    ) {
      content()
    }
  }
}

private enum class PreviewStoreBay { Boxes, Captioned, Empty }

private class StoreBayProvider : PreviewParameterProvider<PreviewStoreBay> {
  override val values = PreviewStoreBay.entries.asSequence()
}

@Composable
private fun StoreBaySample(bay: PreviewStoreBay) {
  val side = Theme.spacing.sm + Theme.borders.regular
  Box(Modifier.padding(Theme.spacing.md).padding(end = Theme.elevation.md, bottom = Theme.elevation.md)) {
    StoreBay(Modifier.fillMaxWidth()) {
      when (bay) {
        PreviewStoreBay.Boxes -> {
          Row(
            Modifier.padding(side),
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          ) {
            Pack.of(PackKind.Decks).take(3).forEach {
              PackBox(it, Modifier.width(Theme.sizes.packBoxFloor))
            }
          }
        }
        PreviewStoreBay.Captioned -> {
          Row(
            Modifier.padding(horizontal = side).padding(top = side),
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          ) {
            listOf(Pack.RecRoom, Pack.Combo).forEach { pack ->
              Column(Modifier.weight(1f)) {
                PackBox(pack, Modifier.fillMaxWidth())
                Text(
                  "A line about it",
                  Modifier.padding(top = Theme.spacing.sm, bottom = Theme.spacing.sm),
                  style = Theme.typography.caption,
                )
              }
            }
          }
        }
        PreviewStoreBay.Empty -> {
          Spacer(Modifier.height(Theme.sizes.packBoxFloor))
        }
      }
    }
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun StoreBayPreview(
  @PreviewParameter(StoreBayProvider::class) bay: PreviewStoreBay,
) {
  PreviewTheme(ground = Ground.Till, fillWindow = false) { StoreBaySample(bay) }
}

@LargeTextPreview
@Composable
private fun StoreBayLargeTextPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) { StoreBaySample(PreviewStoreBay.Captioned) }
}

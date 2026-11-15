package com.pocketvcr.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors

/**
 * The sleeves of a [style] with one tape's print on them, side by side, which is how a sleeve pack
 * is shown before it is bought. With [only] it is that one sleeve. The row scrolls where it
 * is wider than the screen, and the sleeves are printed on paper whatever ground they are on.
 */
@Composable
fun SleeveSamples(
  style: SleeveStyle,
  name: String,
  secondLine: String,
  duration: String,
  picture: ImageBitmap?,
  modifier: Modifier = Modifier,
  only: SleeveColor? = null,
) {
  val width = Theme.sizes.sleeveSample
  CompositionLocalProvider(LocalColors provides Ground.Paper.colors) {
    Row(
      modifier =
        modifier
          .horizontalScroll(rememberScrollState())
          .padding(end = Theme.elevation.md, bottom = Theme.elevation.md)
          .clearAndSetSemantics {},
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
      (only?.let(::listOf) ?: SleeveColor.entries).forEach { color ->
        PrintedSleeve(
          name = name,
          secondLine = secondLine,
          duration = duration,
          sleeveColor = color,
          modifier = Modifier.size(width, width * SleeveHeightForWidth),
          style = style,
          thumbnail =
            picture?.let {
              {
                Image(
                  bitmap = it,
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                )
              }
            },
        )
      }
    }
  }
}

private class SleeveStyleProvider : PreviewParameterProvider<SleeveStyle> {
  override val values = SleeveStyle.entries.asSequence()
}

@Preview
@Composable
private fun SleeveSamplesPreview(
  @PreviewParameter(SleeveStyleProvider::class) style: SleeveStyle,
) {
  Theme {
    SleeveSamples(style = style, name = "Lake weekend", secondLine = "Jul 6, 2024", duration = "31 sec", picture = null)
  }
}

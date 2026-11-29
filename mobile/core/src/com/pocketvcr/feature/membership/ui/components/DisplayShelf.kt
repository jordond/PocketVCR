package com.pocketvcr.feature.membership.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.coerceAtMost
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.pack_deck_description
import com.pocketvcr.resources.pack_on_display
import com.pocketvcr.ui.copy.title
import com.pocketvcr.ui.store.IdleHardware
import com.pocketvcr.ui.store.PackBox
import com.pocketvcr.ui.store.StorePlank
import org.jetbrains.compose.resources.stringResource

private const val DisplayTagTilt = 5f

/**
 * The box and the tag are decoration. Where the set has no room at a readable size, the box is left out.
 */
@Composable
internal fun DisplayShelf(
  deck: DeckStyle,
  modifier: Modifier = Modifier,
) {
  val pack = deck.pack
  val description = stringResource(Res.string.pack_deck_description, stringResource(pack.title))
  val boxWidth = Theme.sizes.packBoxDisplay
  val gap = Theme.spacing.md
  val shade = Theme.elevation.sm
  val setFull = Theme.sizes.idleHardware
  BoxWithConstraints(modifier.widthIn(max = boxWidth + shade + gap + setFull).fillMaxWidth()) {
    val beside = maxWidth - boxWidth - shade - gap
    val boxed = beside >= Theme.sizes.displaySetMin
    val setWidth = (if (boxed) beside else maxWidth).coerceAtMost(setFull)
    Column {
      Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(gap + shade, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
      ) {
        if (boxed) PackBox(pack, Modifier.width(boxWidth).clearAndSetSemantics {})
        Box {
          IdleHardware(deck, description, Modifier.width(setWidth))
          Tag(
            text = Res.string.pack_on_display,
            modifier =
              Modifier
                .align(Alignment.TopEnd)
                .offset(x = -Theme.spacing.sm, y = -Theme.spacing.sm)
                .clearAndSetSemantics {},
            color = Theme.colors.surface,
            tiltDegrees = DisplayTagTilt,
          )
        }
      }
      // The plank's shadow hangs past its right edge.
      StorePlank(Modifier.padding(end = shade))
    }
  }
}

private class DisplayShelfProvider : PreviewParameterProvider<DeckStyle> {
  override val values = DeckStyle.entries.asSequence()
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun DisplayShelfPreview(
  @PreviewParameter(DisplayShelfProvider::class) deck: DeckStyle,
) {
  PreviewTheme(Ground.Till, fillWindow = false) { DisplayShelf(deck) }
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun DisplayShelfSmallPreview() {
  PreviewTheme(Ground.Till, fillWindow = false) {
    DisplayShelf(DeckStyle.entries.last())
  }
}

@LargeTextPreview
@Composable
private fun DisplayShelfLargeTextPreview() {
  PreviewTheme(Ground.Till, fillWindow = false) {
    DisplayShelf(DeckStyle.entries.first())
  }
}

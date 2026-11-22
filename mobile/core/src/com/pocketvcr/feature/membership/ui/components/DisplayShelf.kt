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
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.pack_deck_description
import com.pocketvcr.resources.pack_on_display
import com.pocketvcr.ui.components.HardwarePreview
import com.pocketvcr.ui.components.PackBox
import com.pocketvcr.ui.components.ShelfPlank
import com.pocketvcr.ui.components.title
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource

private const val DisplayTagTilt = 5f

/**
 * A deck pack on display: its box and its set side by side, standing on a plank, with an
 * "On display" tag on the set. The set is the [HardwarePreview] of [deck], with no tape in and
 * nothing to press, and keeps its description; the box and the tag are decoration. Where
 * there is not room for the set at a readable size beside the box, the box is left out.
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
  val setFull = Theme.sizes.hardwarePreview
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
          HardwarePreview(deck, description, Modifier.width(setWidth))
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
      ShelfPlank(Modifier.padding(end = shade))
    }
  }
}

private class DisplayDeckProvider : PreviewParameterProvider<DeckStyle> {
  override val values = DeckStyle.entries.asSequence()
}

@Preview(widthDp = 390)
@Composable
private fun DisplayShelfPreview(
  @PreviewParameter(DisplayDeckProvider::class) deck: DeckStyle,
) {
  Theme {
    Ground(Ground.Till) {
      DisplayShelf(deck, Modifier.padding(Theme.spacing.lg))
    }
  }
}

/** Too narrow for the box, which is left out. */
@Preview(widthDp = 320)
@Composable
private fun DisplayShelfNarrowPreview() {
  Theme {
    Ground(Ground.Till) {
      DisplayShelf(DeckStyle.entries.last(), Modifier.padding(Theme.spacing.lg))
    }
  }
}

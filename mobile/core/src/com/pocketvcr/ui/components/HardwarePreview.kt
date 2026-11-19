package com.pocketvcr.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.ui.theme.Theme

private const val IdleReadout = "0:00:00"

/**
 * A deck pack's television and deck as they stand with no tape in, which is how a deck pack is
 * shown before it is bought. Nothing on them can be pressed.
 */
@Composable
fun HardwarePreview(
  style: DeckStyle,
  description: String,
  modifier: Modifier = Modifier,
) {
  // A joined set is shown as the one box it is in the player.
  val joined = style.hardware.joined
  val gap = if (joined) -televisionJoinOverlap() else Theme.spacing.xs
  CompositionLocalProvider(LocalHardwareSet provides style.hardware, LocalStacked provides joined) {
    Column(
      modifier =
        modifier
          .width(Theme.sizes.hardwarePreview)
          .padding(end = Theme.elevation.lg)
          .semantics { contentDescription = description },
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(gap),
    ) {
      Television(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        BlueScreen(Modifier.matchParentSize())
      }
      Deck(
        readout = IdleReadout,
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        lid = { 1f },
        // One box throws one shadow.
        elevation = if (joined) Theme.elevation.lg else Theme.elevation.none,
      )
    }
  }
}

private class DeckStyleProvider : PreviewParameterProvider<DeckStyle> {
  override val values = DeckStyle.entries.asSequence()
}

@Preview
@Composable
private fun HardwarePreviewPreview(
  @PreviewParameter(DeckStyleProvider::class) style: DeckStyle,
) {
  Theme {
    HardwarePreview(style, description = style.name)
  }
}

package com.pocketvcr.ui.store

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.drawing.PrintedAtOneSize
import com.pocketvcr.ui.drawing.shrinkToFit
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.deck.VcrDeck
import com.pocketvcr.ui.hardware.hardware

private const val IdleReadout = "0:00:00"

internal val Pack.deckStyle: DeckStyle?
  get() = DeckStyle.entries.firstOrNull { it.pack == this }

/**
 * Draws [style]'s own deck, empty and idle, at `Theme.sizes.packDeck` and shrinks it whole to fit. It is decoration.
 */
@Composable
internal fun PackDeck(
  style: DeckStyle,
  modifier: Modifier = Modifier,
) {
  Box(modifier.clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
    CompositionLocalProvider(LocalHardwareSet provides style.hardware) {
      PrintedAtOneSize {
        VcrDeck(
          readout = IdleReadout,
          modifier = Modifier.shrinkToFit().width(Theme.sizes.packDeck),
          lid = { 1f },
        )
      }
    }
  }
}

private class PackDeckProvider : PreviewParameterProvider<DeckStyle> {
  override val values = DeckStyle.entries.asSequence()
}

@Preview
@Composable
private fun PackDeckPreview(
  @PreviewParameter(PackDeckProvider::class) style: DeckStyle,
) {
  PreviewTheme(ground = Ground.Till, fillWindow = false) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      PackDeck(style, Modifier.width(Theme.sizes.packDeck))
      Box(Modifier.size(Theme.sizes.storeThumb).background(style.pack.thumb.ground)) {
        PackDeck(style, Modifier.size(Theme.sizes.storeThumb))
      }
    }
  }
}

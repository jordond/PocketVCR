package com.pocketvcr.ui.store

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
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.LocalStacked
import com.pocketvcr.ui.hardware.deck.VcrDeck
import com.pocketvcr.ui.hardware.hardware
import com.pocketvcr.ui.hardware.television.BlueScreen
import com.pocketvcr.ui.hardware.television.Television
import com.pocketvcr.ui.hardware.television.televisionJoinOverlap

// Shows a deck at rest: a clock at zero, no tape in.
internal const val IdleReadout = "0:00:00"

@Composable
internal fun IdleHardware(
  style: DeckStyle,
  description: String,
  modifier: Modifier = Modifier,
) {
  val joined = style.hardware.joined
  val gap = if (joined) -televisionJoinOverlap() else Theme.spacing.xs
  CompositionLocalProvider(LocalHardwareSet provides style.hardware, LocalStacked provides joined) {
    Column(
      modifier =
        modifier
          .width(Theme.sizes.idleHardware)
          .padding(end = Theme.elevation.lg)
          .semantics { contentDescription = description },
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(gap),
    ) {
      Television(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        BlueScreen(Modifier.matchParentSize())
      }
      VcrDeck(
        readout = IdleReadout,
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        lid = { 1f },
        // One box throws one shadow.
        elevation = if (joined) Theme.elevation.lg else Theme.elevation.none,
      )
    }
  }
}

private class IdleHardwareProvider : PreviewParameterProvider<DeckStyle> {
  override val values = DeckStyle.entries.asSequence()
}

@Preview
@Composable
private fun IdleHardwarePreview(
  @PreviewParameter(IdleHardwareProvider::class) style: DeckStyle,
) {
  PreviewTheme(ground = Ground.Till, fillWindow = false) {
    IdleHardware(style, description = style.name)
  }
}

@LargeTextPreview
@Composable
private fun IdleHardwareLargeTextPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) {
    IdleHardware(DeckStyle.entries.first(), description = "")
  }
}

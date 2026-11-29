package com.pocketvcr.feature.library.ui.label.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.designsystem.kit.layout.ScrollingRow
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.label.LabelMakerAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.label_stickers
import com.pocketvcr.resources.label_stickers_hint
import com.pocketvcr.ui.sleeve.LabelStickerDot
import com.pocketvcr.ui.sleeve.color
import dev.stateholder.dispatcher.Dispatcher
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun StickerTray(
  stickers: List<LabelSticker>,
  tray: List<LabelSticker>,
  dispatcher: Dispatcher<LabelMakerAction>,
  modifier: Modifier = Modifier,
) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Text(Res.string.label_stickers, style = Theme.typography.caption)
    ScrollingRow {
      tray.forEach { sticker ->
        val on = sticker in stickers
        val ring = Theme.shapes.circle
        Box(
          Modifier
            .toggleable(value = on, role = Role.Checkbox) { dispatcher(LabelMakerAction.ToggleSticker(sticker)) }
            .then(if (on) Modifier.border(Theme.borders.regular, Theme.colors.focusRing, ring) else Modifier)
            .padding(Theme.borders.regular + Theme.spacing.xxs),
        ) {
          LabelStickerDot(sticker)
        }
      }
    }
    Text(
      stringResource(Res.string.label_stickers_hint, LabelSticker.MostOnATape),
      color = Theme.colors.contentMuted,
      style = Theme.typography.caption,
    )
  }
}

// The stickers on the sleeve.
private class StickerTrayProvider : PreviewParameterProvider<List<LabelSticker>> {
  override val values = sequenceOf(emptyList(), LabelSticker.entries.take(1), LabelSticker.entries.take(3))
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun StickerTrayPreview(
  @PreviewParameter(StickerTrayProvider::class) stickers: List<LabelSticker>,
) {
  PreviewTheme(ground = Ground.Night, fillWindow = false) {
    StickerTray(stickers, LabelSticker.entries, dispatcher = {})
  }
}

@LargeTextPreview
@Composable
private fun StickerTrayLargeTextPreview() {
  PreviewTheme(ground = Ground.Night, fillWindow = false) {
    StickerTray(
      LabelSticker.entries.take(1),
      LabelSticker.entries,
      dispatcher = {},
    )
  }
}

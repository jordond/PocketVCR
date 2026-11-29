package com.pocketvcr.designsystem.kit.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

@Composable
internal fun EmptyState(
  title: String,
  modifier: Modifier = Modifier,
  body: String? = null,
  illustration: (@Composable () -> Unit)? = null,
  action: (@Composable () -> Unit)? = null,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(Theme.spacing.xl),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    illustration?.invoke()
    Text(title, style = Theme.typography.title, textAlign = TextAlign.Center)
    if (body != null) {
      Text(
        body,
        color = Theme.colors.contentMuted,
        style = Theme.typography.bodyLarge,
        textAlign = TextAlign.Center,
      )
    }
    action?.invoke()
  }
}

private class PreviewEmptyState(
  val title: String,
  val body: String? = null,
  val action: Boolean = false,
  val ground: Ground = Ground.Paper,
)

private class EmptyStateProvider : PreviewParameterProvider<PreviewEmptyState> {
  override val values =
    sequenceOf(
      PreviewEmptyState(
        title = "No tapes yet",
        body = "Pick a video and it comes back as a tape on this shelf.",
        action = true,
      ),
      PreviewEmptyState(title = "Nothing to show"),
      PreviewEmptyState(
        title = "None of the videos on this tape are on this device any more",
        body = "The videos were moved or deleted from the photo library. Pick them again to put them back on the tape.",
        action = true,
      ),
      PreviewEmptyState(title = "No tapes yet", body = "Pick a video to start.", action = true, ground = Ground.Aisle),
    )
}

@Preview
@Composable
private fun EmptyStatePreview(
  @PreviewParameter(EmptyStateProvider::class) state: PreviewEmptyState,
) {
  PreviewTheme(state.ground, fillWindow = false) {
    EmptyState(
      title = state.title,
      body = state.body,
      illustration = { Icon(Icons.File, size = Theme.sizes.illustrationMin) },
      action =
        if (state.action) {
          { Button(onClick = {}, leadingIcon = Icons.Add) { Text("Pick a video") } }
        } else {
          null
        },
    )
  }
}

@LargeTextPreview
@Composable
private fun EmptyStateLargeTextPreview(
  @PreviewParameter(EmptyStateProvider::class) state: PreviewEmptyState,
) = EmptyStatePreview(state)

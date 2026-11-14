package com.pocketvcr.ui.kit

import androidx.compose.foundation.background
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
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.theme.Theme

@Composable
fun EmptyState(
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
    )
}

@Preview
@Composable
private fun EmptyStatePreview(
  @PreviewParameter(EmptyStateProvider::class) state: PreviewEmptyState,
) {
  Theme {
    EmptyState(
      title = state.title,
      modifier = Modifier.background(Theme.colors.ground),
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

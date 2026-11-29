package com.pocketvcr.feature.player.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.feedback.ProgressBar
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.player.ui.PlayerAction
import com.pocketvcr.feature.player.ui.PlayerWait
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_note_waiting
import com.pocketvcr.resources.player_wait_cancel
import com.pocketvcr.resources.player_wait_copy
import com.pocketvcr.resources.player_wait_download
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

/**
 * Sits on its own ground, because the wait can fall on any step's ground and on the bare player after a retry.
 */
@Composable
internal fun WaitPanel(
  wait: PlayerWait,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  GroundSurface(
    ground = Ground.Paper,
    modifier =
      modifier
        .padding(Theme.spacing.screenSide)
        .widthIn(max = Theme.sizes.dialogMaxWidth)
        .clip(Theme.shapes.md),
  ) {
    Column(
      modifier = Modifier.padding(Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      val line =
        when (wait.reason) {
          PlayerWait.Reason.Downloading -> Res.string.player_wait_download
          PlayerWait.Reason.Copying -> Res.string.player_wait_copy
          PlayerWait.Reason.Waiting -> Res.string.contents_note_waiting
        }
      Text(line, style = Theme.typography.body, textAlign = TextAlign.Center)
      ProgressBar(progress = wait.fraction, contentDescription = stringResource(line))
      Button(
        text = Res.string.player_wait_cancel,
        onClick = dispatcher.rememberRelay(PlayerAction.CancelWait),
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
      )
    }
  }
}

private class WaitProvider : PreviewParameterProvider<PlayerWait> {
  override val values =
    sequenceOf(
      PlayerWait(PlayerWait.Reason.Downloading, fraction = 0.35f),
      PlayerWait(PlayerWait.Reason.Copying, fraction = 0.8f),
      PlayerWait(PlayerWait.Reason.Waiting, fraction = 0f),
    )
}

@Preview
@Composable
private fun WaitPanelPreview(
  @PreviewParameter(WaitProvider::class) wait: PlayerWait,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) { WaitPanel(wait = wait, dispatcher = {}) }
}

@LargeTextPreview
@Composable
private fun WaitPanelLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    WaitPanel(wait = PlayerWait(PlayerWait.Reason.Copying, fraction = 0.8f), dispatcher = {})
  }
}

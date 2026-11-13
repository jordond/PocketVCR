package com.pocketvcr.feature.deck.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import com.pocketvcr.feature.deck.ui.PlayerAction
import com.pocketvcr.feature.deck.ui.PlayerWait
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.player_wait_cancel
import com.pocketvcr.resources.player_wait_copy
import com.pocketvcr.resources.player_wait_download
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.ProgressBar
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

/**
 * What the takeover shows while a video is downloaded or its 1080p copy is made. It sits on
 * its own ground, because the wait can fall on any step's ground and on the bare player after a retry.
 */
@Composable
internal fun WaitPanel(
  wait: PlayerWait,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  Ground(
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

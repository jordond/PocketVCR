package com.pocketvcr.feature.trim.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.feature.trim.ui.Phase
import com.pocketvcr.feature.trim.ui.Stage
import com.pocketvcr.feature.trim.ui.Status
import com.pocketvcr.feature.trim.ui.Trim
import com.pocketvcr.feature.trim.ui.TrimAction
import com.pocketvcr.feature.trim.ui.TrimModel
import com.pocketvcr.feature.trim.ui.canClear
import com.pocketvcr.feature.trim.ui.canKeep
import com.pocketvcr.feature.trim.ui.canZoom
import com.pocketvcr.feature.trim.ui.fromPlayer
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.player_wait_download
import com.pocketvcr.resources.taping_line_cloud
import com.pocketvcr.resources.trim_ask_body
import com.pocketvcr.resources.trim_ask_continue
import com.pocketvcr.resources.trim_ask_discard
import com.pocketvcr.resources.trim_ask_title
import com.pocketvcr.resources.trim_back_to_tape
import com.pocketvcr.resources.trim_failed
import com.pocketvcr.resources.trim_failed_no_space
import com.pocketvcr.resources.trim_failed_stopped
import com.pocketvcr.resources.trim_header_player
import com.pocketvcr.resources.trim_join_line
import com.pocketvcr.resources.trim_keep
import com.pocketvcr.resources.trim_preparing
import com.pocketvcr.resources.trim_preparing_description
import com.pocketvcr.resources.trim_scale_close_up
import com.pocketvcr.resources.trim_scale_whole
import com.pocketvcr.resources.trim_status_both
import com.pocketvcr.resources.trim_status_close_up
import com.pocketvcr.resources.trim_status_end
import com.pocketvcr.resources.trim_status_from_player
import com.pocketvcr.resources.trim_status_minimum
import com.pocketvcr.resources.trim_status_none
import com.pocketvcr.resources.trim_status_paused
import com.pocketvcr.resources.trim_status_previewing
import com.pocketvcr.resources.trim_status_start
import com.pocketvcr.resources.trim_status_unfit
import com.pocketvcr.resources.trim_tag
import com.pocketvcr.resources.trim_title
import com.pocketvcr.resources.trim_too_short
import com.pocketvcr.resources.trim_unavailable_gone
import com.pocketvcr.resources.trim_unavailable_not_ready
import com.pocketvcr.resources.trim_unfit
import com.pocketvcr.resources.trim_whole
import com.pocketvcr.resources.trim_zoom_in
import com.pocketvcr.resources.trim_zoom_out
import com.pocketvcr.ui.components.clock
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Dialog
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.ProgressBar
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Back, the title, and the tag that names the video. Opened from the player, back says where it goes. */
@Composable
internal fun TrimHeader(
  state: TrimModel.State,
  dispatcher: Dispatcher<TrimAction>,
  modifier: Modifier = Modifier,
) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
    Row(
      Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
      IconButton(
        icon = Icons.Back,
        contentDescription =
          stringResource(
            if (state.fromPlayer) Res.string.trim_back_to_tape else Res.string.action_back,
          ),
        onClick = dispatcher.rememberRelay(TrimAction.Back),
      )
      ScreenTitle(Res.string.trim_title, style = Theme.typography.title)
      Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
        Tag(stringResource(Res.string.trim_tag, state.number, state.of), color = Theme.colors.surface)
      }
    }
    if (state.fromPlayer) {
      Text(Res.string.trim_header_player, color = Theme.colors.contentMuted, style = Theme.typography.caption)
    }
  }
}

/** What is wrong with the video, or what is being waited for, in a card above the bar. Null when there is nothing to say. */
@Composable
internal fun TrimBanner(
  state: TrimModel.State,
  modifier: Modifier = Modifier,
) {
  val phase = state.phase
  val text =
    when {
      phase is Phase.Preparing -> {
        if (phase.stage == Stage.Download) {
          stringResource(Res.string.taping_line_cloud, state.number)
        } else {
          stringResource(Res.string.trim_preparing)
        }
      }
      phase is Phase.Unavailable && phase.reason == Phase.Unavailable.Why.Gone -> {
        stringResource(
          Res.string.trim_unavailable_gone,
        )
      }
      phase is Phase.Unavailable -> {
        stringResource(Res.string.trim_unavailable_not_ready)
      }
      phase is Phase.Failed && phase.error == MediaError.NoSpace -> {
        stringResource(Res.string.trim_failed_no_space)
      }
      phase is Phase.Failed && phase.error == MediaError.Interrupted -> {
        stringResource(Res.string.trim_failed_stopped)
      }
      phase is Phase.Failed -> {
        stringResource(Res.string.trim_failed)
      }
      phase is Phase.TooShort -> {
        pluralStringResource(Res.plurals.trim_too_short, phase.seconds, phase.seconds)
      }
      state.unfit -> {
        stringResource(Res.string.trim_unfit)
      }
      else -> {
        null
      }
    } ?: return
  Surface(modifier.fillMaxWidth(), shape = Theme.shapes.xs, borderWidth = Theme.borders.thin) {
    Column(
      Modifier.padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xs),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
      Text(text, style = Theme.typography.label)
      if (phase is Phase.Preparing) {
        ProgressBar(
          phase.fraction ?: 0f,
          contentDescription =
            stringResource(
              if (phase.stage ==
                Stage.Download
              ) {
                Res.string.player_wait_download
              } else {
                Res.string.trim_preparing_description
              },
            ),
          thin = true,
        )
      }
    }
  }
}

/** What the bar shows, and the key that narrows it to the close-up. A video of 30 seconds or less has no such key. */
@Composable
internal fun TrimScaleLine(
  state: TrimModel.State,
  dispatcher: Dispatcher<TrimAction>,
  modifier: Modifier = Modifier,
) {
  // As tall as the key, so the bar does not move when a long video's key comes in once it is loaded.
  Row(
    modifier.fillMaxWidth().heightIn(min = Theme.sizes.controlSmall),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    if (state.ready) {
      Text(
        text =
          if (state.zoomed) {
            stringResource(Res.string.trim_scale_close_up, state.windowStart.clock(), state.windowEnd.clock())
          } else {
            stringResource(Res.string.trim_scale_whole, state.length.clock())
          },
        modifier = Modifier.weight(1f),
        color = Theme.colors.contentMuted,
        style = Theme.typography.caption,
      )
    } else {
      Row(Modifier.weight(1f)) {}
    }
    // Not while loading: until the length is known it is not known whether there is a close-up.
    if (state.ready && state.length > Trim.CloseUp) {
      Button(
        text = if (state.zoomed) Res.string.trim_zoom_out else Res.string.trim_zoom_in,
        onClick = dispatcher.rememberRelay(TrimAction.ToggleZoom),
        variant = if (state.zoomed) ButtonVariant.Highlight else ButtonVariant.Outline,
        size = ButtonSize.Small,
        enabled = state.canZoom,
        leadingIcon = Icons.Zoom,
      )
    }
  }
}

/** The one line that says what just happened or what to do next. It is read out when it changes. */
@Composable
internal fun TrimStatusLine(
  status: Status,
  modifier: Modifier = Modifier,
) {
  val text =
    stringResource(
      when (status) {
        Status.Whole -> Res.string.trim_status_none
        Status.StartSet -> Res.string.trim_status_start
        Status.Both -> Res.string.trim_status_both
        Status.CloseUp -> Res.string.trim_status_close_up
        Status.Paused -> Res.string.trim_status_paused
        Status.Previewing -> Res.string.trim_status_previewing
        Status.Minimum -> Res.string.trim_status_minimum
        Status.VideoEnd -> Res.string.trim_status_end
        Status.FromPlayer -> Res.string.trim_status_from_player
        Status.Unfit -> Res.string.trim_status_unfit
      },
    )
  Text(
    text,
    modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    color = Theme.colors.content,
    style = Theme.typography.caption,
  )
}

@Composable
internal fun TrimJoinLine(modifier: Modifier = Modifier) {
  Text(
    Res.string.trim_join_line,
    modifier.fillMaxWidth(),
    color = Theme.colors.contentMuted,
    style = Theme.typography.caption,
  )
}

/** "Whole video" and "Keep this part", side by side, or one over the other at the largest text size. */
@Composable
internal fun TrimButtons(
  state: TrimModel.State,
  stacked: Boolean,
  dispatcher: Dispatcher<TrimAction>,
  modifier: Modifier = Modifier,
) {
  val whole: @Composable (Modifier) -> Unit = { each ->
    Button(
      text = Res.string.trim_whole,
      onClick = dispatcher.rememberRelay(TrimAction.WholeVideo),
      modifier = each,
      variant = ButtonVariant.Outline,
      enabled = state.canClear,
      fullWidth = true,
    )
  }
  val keep: @Composable (Modifier) -> Unit = { each ->
    Button(
      text = Res.string.trim_keep,
      onClick = dispatcher.rememberRelay(TrimAction.Keep),
      modifier = each,
      enabled = state.canKeep,
      fullWidth = true,
    )
  }
  if (stacked) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
      keep(Modifier)
      whole(Modifier)
    }
  } else {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
      whole(Modifier.weight(1f))
      keep(Modifier.weight(1f))
    }
  }
}

/** Back with a change asks, and never throws the change away silently. */
@Composable
internal fun KeepQuestion(
  visible: Boolean,
  dispatcher: Dispatcher<TrimAction>,
) {
  Dialog(
    visible = visible,
    onDismiss = dispatcher.rememberRelay(TrimAction.CarryOn),
    title = stringResource(Res.string.trim_ask_title),
    body = stringResource(Res.string.trim_ask_body),
  ) {
    Button(text = Res.string.trim_keep, onClick = dispatcher.rememberRelay(TrimAction.Keep), size = ButtonSize.Small)
    Button(
      text = Res.string.trim_ask_discard,
      onClick = dispatcher.rememberRelay(TrimAction.Discard),
      variant = ButtonVariant.Outline,
      size = ButtonSize.Small,
    )
    Button(
      text = Res.string.trim_ask_continue,
      onClick = dispatcher.rememberRelay(TrimAction.CarryOn),
      variant = ButtonVariant.Outline,
      size = ButtonSize.Small,
    )
  }
}

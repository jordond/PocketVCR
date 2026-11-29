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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.feedback.ProgressBar
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.kit.overlay.Dialog
import com.pocketvcr.designsystem.kit.text.ScreenTitle
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.trim.ui.PrepareStage
import com.pocketvcr.feature.trim.ui.TrimAction
import com.pocketvcr.feature.trim.ui.TrimMeasures
import com.pocketvcr.feature.trim.ui.TrimModel
import com.pocketvcr.feature.trim.ui.TrimPhase
import com.pocketvcr.feature.trim.ui.TrimSample
import com.pocketvcr.feature.trim.ui.TrimStatus
import com.pocketvcr.feature.trim.ui.canClear
import com.pocketvcr.feature.trim.ui.canKeep
import com.pocketvcr.feature.trim.ui.canZoom
import com.pocketvcr.feature.trim.ui.fromPlayer
import com.pocketvcr.feature.trim.ui.trimState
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
import com.pocketvcr.ui.copy.clock
import com.pocketvcr.ui.print.BackButton
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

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
      BackButton(
        onClick = dispatcher.rememberRelay(TrimAction.Back),
        label = stringResource(if (state.fromPlayer) Res.string.trim_back_to_tape else Res.string.action_back),
        elevation = Theme.elevation.none,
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

@Composable
internal fun TrimBanner(
  state: TrimModel.State,
  modifier: Modifier = Modifier,
) {
  val phase = state.phase
  val text =
    when {
      phase is TrimPhase.Preparing -> {
        if (phase.stage == PrepareStage.Download) {
          stringResource(Res.string.taping_line_cloud, state.number)
        } else {
          stringResource(Res.string.trim_preparing)
        }
      }
      phase is TrimPhase.Unavailable && phase.reason == TrimPhase.Unavailable.Why.Gone -> {
        stringResource(
          Res.string.trim_unavailable_gone,
        )
      }
      phase is TrimPhase.Unavailable -> {
        stringResource(Res.string.trim_unavailable_not_ready)
      }
      phase is TrimPhase.Failed && phase.error == MediaError.NoSpace -> {
        stringResource(Res.string.trim_failed_no_space)
      }
      phase is TrimPhase.Failed && phase.error == MediaError.Interrupted -> {
        stringResource(Res.string.trim_failed_stopped)
      }
      phase is TrimPhase.Failed -> {
        stringResource(Res.string.trim_failed)
      }
      phase is TrimPhase.TooShort -> {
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
      if (phase is TrimPhase.Preparing) {
        ProgressBar(
          phase.fraction ?: 0f,
          contentDescription =
            stringResource(
              if (phase.stage ==
                PrepareStage.Download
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
    if (state.ready && state.length > TrimMeasures.CloseUp) {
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

@Composable
internal fun TrimStatusLine(
  status: TrimStatus,
  modifier: Modifier = Modifier,
) {
  val text =
    stringResource(
      when (status) {
        TrimStatus.Whole -> Res.string.trim_status_none
        TrimStatus.StartSet -> Res.string.trim_status_start
        TrimStatus.Both -> Res.string.trim_status_both
        TrimStatus.CloseUp -> Res.string.trim_status_close_up
        TrimStatus.Paused -> Res.string.trim_status_paused
        TrimStatus.Previewing -> Res.string.trim_status_previewing
        TrimStatus.Minimum -> Res.string.trim_status_minimum
        TrimStatus.VideoEnd -> Res.string.trim_status_end
        TrimStatus.FromPlayer -> Res.string.trim_status_from_player
        TrimStatus.Unfit -> Res.string.trim_status_unfit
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
      modifier = each.fillMaxWidth(),
      variant = ButtonVariant.Outline,
      enabled = state.canClear,
    )
  }
  val keep: @Composable (Modifier) -> Unit = { each ->
    Button(
      text = Res.string.trim_keep,
      onClick = dispatcher.rememberRelay(TrimAction.Keep),
      modifier = each.fillMaxWidth(),
      enabled = state.canKeep,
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

/**
 * Back with a change asks, and never throws the change away silently.
 */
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

private class TrimStatusLineProvider : PreviewParameterProvider<TrimStatus> {
  override val values = TrimStatus.entries.asSequence()
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TrimStatusLinePreview(
  @PreviewParameter(TrimStatusLineProvider::class) status: TrimStatus,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) { TrimStatusLine(status) }
}

@LargeTextPreview
@Composable
private fun TrimStatusLineLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    TrimStatusLine(TrimStatus.Both, Modifier.padding(Theme.spacing.md))
  }
}

private class TrimBannerProvider : PreviewParameterProvider<TrimModel.State> {
  override val values =
    sequenceOf(
      trimState(TrimSample.Both).copy(phase = TrimPhase.Preparing(fraction = 0.4f, stage = PrepareStage.Download)),
      trimState(TrimSample.Both).copy(phase = TrimPhase.Preparing(fraction = null)),
      trimState(TrimSample.Both).copy(phase = TrimPhase.Unavailable(TrimPhase.Unavailable.Why.Gone)),
      trimState(TrimSample.Both).copy(phase = TrimPhase.Unavailable(TrimPhase.Unavailable.Why.NotReady)),
      trimState(TrimSample.Both).copy(phase = TrimPhase.Failed(MediaError.NoSpace)),
      trimState(TrimSample.Short),
      trimState(TrimSample.Unfit),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TrimBannerPreview(
  @PreviewParameter(TrimBannerProvider::class) state: TrimModel.State,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) { TrimBanner(state) }
}

private class TrimHeaderProvider : PreviewParameterProvider<TrimModel.State> {
  override val values = sequenceOf(trimState(TrimSample.Both), trimState(TrimSample.FromPlayer))
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TrimHeaderPreview(
  @PreviewParameter(TrimHeaderProvider::class) state: TrimModel.State,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) { TrimHeader(state, dispatcher = {}) }
}

private class TrimButtonsProvider : PreviewParameterProvider<Boolean> {
  override val values = sequenceOf(false, true)
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TrimButtonsPreview(
  @PreviewParameter(TrimButtonsProvider::class) stacked: Boolean,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    TrimButtons(trimState(TrimSample.Both), stacked = stacked, dispatcher = {})
  }
}

@LargeTextPreview
@Composable
private fun TrimButtonsLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    TrimButtons(trimState(TrimSample.Both), stacked = true, dispatcher = {}, Modifier.padding(Theme.spacing.md))
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun KeepQuestionPreview() {
  PreviewTheme(ground = Ground.Night) { KeepQuestion(visible = true, dispatcher = {}) }
}

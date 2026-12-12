package com.pocketvcr.ui.cannotplay

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.core.model.crash.FailureTrigger
import com.pocketvcr.core.model.crash.MediaFailure
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.media.VideoFormat
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.overlay.Dialog
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.rememberLast
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.cannot_play_ok
import com.pocketvcr.resources.cannot_play_report_note
import com.pocketvcr.resources.cannot_play_send
import com.pocketvcr.resources.cannot_play_title
import com.pocketvcr.resources.cannot_play_unknown
import com.pocketvcr.resources.cannot_play_unreadable
import com.pocketvcr.resources.cannot_play_unsupported
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Holds a picked video that will not play: the [failure] a report sends, and its [format] when that was read.
 */
@Immutable
internal data class CannotPlay(
  val failure: MediaFailure,
  val format: VideoFormat? = null,
)

/**
 * Says a picked video will not play, with the format it is in when that was read. [canSend] offers a report, which
 * [onSend] sends; either button then closes it through [onDismiss].
 */
@Composable
internal fun CannotPlayDialog(
  cannotPlay: CannotPlay?,
  canSend: Boolean,
  onSend: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  // The dialog fades out after the failure is cleared, and keeps its words while it does.
  val shown = rememberLast(cannotPlay) ?: return
  Dialog(
    visible = cannotPlay != null,
    onDismiss = onDismiss,
    title = stringResource(Res.string.cannot_play_title),
    modifier = modifier,
    body = stringResource(shown.failure.error.reason),
    content = {
      shown.format?.let { Text(it.summary, style = Theme.typography.caption) }
      if (canSend) Text(stringResource(Res.string.cannot_play_report_note), style = Theme.typography.caption)
    },
  ) {
    if (canSend) {
      Button(Res.string.cannot_play_send, onClick = onSend, variant = ButtonVariant.Outline, size = ButtonSize.Small)
    }
    Button(Res.string.cannot_play_ok, onClick = onDismiss, size = ButtonSize.Small)
  }
}

private val MediaError.reason: StringResource
  get() =
    when (this) {
      MediaError.Unsupported -> {
        Res.string.cannot_play_unsupported
      }
      MediaError.Unreadable -> {
        Res.string.cannot_play_unreadable
      }
      MediaError.NoSpace, MediaError.Interrupted, MediaError.Busy, is MediaError.Unknown -> {
        Res.string.cannot_play_unknown
      }
    }

/**
 * Reads as `Hevc · 3840×2160 · 10-bit · Pq · 60 fps`: the codec, the size and what makes it hard to play.
 */
internal val VideoFormat.summary: String
  get() =
    listOfNotNull(
      videoCodec,
      "$codedWidth×$codedHeight",
      bitDepth?.takeIf { it > 8 }?.let { "$it-bit" },
      hdr,
      frameRate?.let { "${it.toInt()} fps" },
    ).joinToString(" · ")

private val PreviewFormat =
  VideoFormat(
    videoCodec = "Hevc",
    codecName = "hvc1",
    codedWidth = 3840,
    codedHeight = 2160,
    rotation = 90,
    frameRate = 60f,
    bitDepth = 10,
    colorSpace = "Bt2020",
    hdr = "Pq",
    audioCodec = "Aac",
  )

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun CannotPlayDialogPreview() {
  PreviewTheme(ground = Ground.Night) {
    CannotPlayDialog(
      cannotPlay = CannotPlay(MediaFailure(MediaError.Unsupported, FailureTrigger.Import), PreviewFormat),
      canSend = true,
      onSend = {},
      onDismiss = {},
    )
  }
}

@LargeTextPreview
@Composable
private fun CannotPlayDialogLargeTextPreview() = CannotPlayDialogPreview()

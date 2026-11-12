package app.bekindrewind.feature.export.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.bekindrewind.core.domain.look.PictureShape
import app.bekindrewind.core.platform.files.Destination
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.feature.export.ui.ExportAction
import app.bekindrewind.feature.export.ui.ExportModel.Step
import app.bekindrewind.feature.export.ui.TextChoice
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.export_busy
import app.bekindrewind.resources.export_cancel
import app.bekindrewind.resources.export_cancel_body
import app.bekindrewind.resources.export_cancel_confirm
import app.bekindrewind.resources.export_cancel_keep
import app.bekindrewind.resources.export_cancel_title
import app.bekindrewind.resources.export_close
import app.bekindrewind.resources.export_failed_busy
import app.bekindrewind.resources.export_failed_close
import app.bekindrewind.resources.export_failed_interrupted
import app.bekindrewind.resources.export_failed_no_space
import app.bekindrewind.resources.export_failed_retry
import app.bekindrewind.resources.export_failed_title
import app.bekindrewind.resources.export_failed_unknown
import app.bekindrewind.resources.export_failed_unreadable
import app.bekindrewind.resources.export_failed_unsupported
import app.bekindrewind.resources.export_picture
import app.bekindrewind.resources.export_picture_cropped
import app.bekindrewind.resources.export_picture_note
import app.bekindrewind.resources.export_picture_original
import app.bekindrewind.resources.export_progress_description
import app.bekindrewind.resources.export_progress_minutes_left
import app.bekindrewind.resources.export_progress_percent
import app.bekindrewind.resources.export_progress_seconds_left
import app.bekindrewind.resources.export_quality
import app.bekindrewind.resources.export_quality_option
import app.bekindrewind.resources.export_save_file
import app.bekindrewind.resources.export_save_gallery
import app.bekindrewind.resources.export_save_share
import app.bekindrewind.resources.export_size
import app.bekindrewind.resources.export_size_gigabytes
import app.bekindrewind.resources.export_size_megabytes
import app.bekindrewind.resources.export_size_short
import app.bekindrewind.resources.export_size_unknown
import app.bekindrewind.resources.export_start
import app.bekindrewind.resources.export_text
import app.bekindrewind.resources.export_text_date
import app.bekindrewind.resources.export_text_play
import app.bekindrewind.ui.TestTags
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonSize
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.Dialog
import app.bekindrewind.ui.kit.ProgressBar
import app.bekindrewind.ui.kit.RadioGroup
import app.bekindrewind.ui.kit.SegmentedControl
import app.bekindrewind.ui.kit.Switch
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

private const val PercentOfFraction = 100
private const val BytesPerMegabyte = 1_000_000L
private const val MegabytesPerGigabyte = 1_000L
private const val TenthsPerWhole = 10L
private const val SecondsPerMinute = 60L

@Composable
internal fun ExportStepContent(
  step: Step,
  destinations: List<Destination>,
  dispatcher: Dispatcher<ExportAction>,
) {
  when (step) {
    is Step.Options -> OptionsContent(step, dispatcher)
    is Step.Progress -> ProgressContent(step)
    is Step.Done -> DoneContent(destinations, dispatcher)
    is Step.Failed -> Unit
  }
}

@Composable
private fun OptionsContent(
  step: Step.Options,
  dispatcher: Dispatcher<ExportAction>,
) {
  Labelled(Res.string.export_quality) {
    SegmentedControl(
      value = step.quality,
      onValueChange = { dispatcher(ExportAction.SetQuality(it)) },
      options = step.offered,
      modifier = Modifier.fillMaxWidth(),
      label = { stringResource(Res.string.export_quality_option, it.heightPx) },
    )
  }
  Labelled(Res.string.export_text) {
    Switch(
      checked = step.text != TextChoice.Off,
      onCheckedChange = {
        dispatcher(ExportAction.SetOnScreenText(if (it) TextChoice.PlayAndCounter else TextChoice.Off))
      },
      contentDescription = stringResource(Res.string.export_text),
    )
    if (step.text != TextChoice.Off) {
      RadioGroup(
        value = step.text,
        onValueChange = { dispatcher(ExportAction.SetOnScreenText(it)) },
        options = listOf(TextChoice.PlayAndCounter, TextChoice.DateStamp),
        contentDescription = stringResource(Res.string.export_text),
        label = {
          stringResource(if (it == TextChoice.DateStamp) Res.string.export_text_date else Res.string.export_text_play)
        },
      )
    }
  }
  Labelled(Res.string.export_picture) {
    Text(
      if (step.shape ==
        PictureShape.Original
      ) {
        Res.string.export_picture_original
      } else {
        Res.string.export_picture_cropped
      },
      style = Theme.typography.bodyLarge,
    )
    Text(Res.string.export_picture_note, color = Theme.colors.contentMuted, style = Theme.typography.caption)
  }
  Labelled(Res.string.export_size) {
    val short = step.enoughSpace == false
    Text(
      text = if (short) stringResource(Res.string.export_size_short) else sizeText(step.estimateBytes),
      color = if (short) Theme.colors.danger else Theme.colors.content,
      style = Theme.typography.bodyLarge,
    )
  }
  if (step.anotherTapeExporting) {
    Text(Res.string.export_busy, color = Theme.colors.contentMuted, style = Theme.typography.body)
  }
}

@Composable
private fun ProgressContent(step: Step.Progress) {
  val percent = (step.fraction.coerceIn(0f, 1f) * PercentOfFraction).toInt()
  ProgressBar(
    progress = step.fraction,
    contentDescription = stringResource(Res.string.export_progress_description),
  )
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(stringResource(Res.string.export_progress_percent, percent), style = Theme.typography.bodyLarge)
    step.remaining?.let { Text(remainingText(it), color = Theme.colors.contentMuted, style = Theme.typography.body) }
  }
}

@Composable
private fun DoneContent(
  destinations: List<Destination>,
  dispatcher: Dispatcher<ExportAction>,
) {
  destinations.forEach { destination ->
    Button(
      text =
        when (destination) {
          Destination.Gallery -> Res.string.export_save_gallery
          Destination.File -> Res.string.export_save_file
          Destination.Share -> Res.string.export_save_share
        },
      onClick = { dispatcher(ExportAction.Save(destination)) },
      variant = ButtonVariant.Outline,
      fullWidth = true,
    )
  }
}

/** The step's primary button, which is fixed at the bottom of the screen. */
@Composable
internal fun StepButton(
  step: Step,
  dispatcher: Dispatcher<ExportAction>,
  modifier: Modifier = Modifier,
) {
  when (step) {
    is Step.Options -> {
      Button(
        text = Res.string.export_start,
        onClick = dispatcher.rememberRelay(ExportAction.Start),
        modifier = modifier.testTag(TestTags.ExportStart),
        size = ButtonSize.Large,
        enabled = step.canStart,
        fullWidth = true,
      )
    }
    is Step.Progress -> {
      Button(
        text = Res.string.export_cancel,
        onClick = dispatcher.rememberRelay(ExportAction.AskCancel),
        modifier = modifier,
        variant = ButtonVariant.Outline,
        fullWidth = true,
      )
    }
    is Step.Done -> {
      Button(
        text = Res.string.export_close,
        onClick = dispatcher.rememberRelay(ExportAction.Back),
        modifier = modifier,
        size = ButtonSize.Large,
        fullWidth = true,
      )
    }
    is Step.Failed -> {
      Unit
    }
  }
}

/** The cancel question of the progress step, and the failure of the last step. */
@Composable
internal fun ExportDialogs(
  step: Step,
  dispatcher: Dispatcher<ExportAction>,
) {
  Dialog(
    visible = step is Step.Progress && step.confirmCancel,
    onDismiss = dispatcher.rememberRelay(ExportAction.DismissCancel),
    title = stringResource(Res.string.export_cancel_title),
    body = stringResource(Res.string.export_cancel_body),
  ) {
    Button(
      text = Res.string.export_cancel_keep,
      onClick = dispatcher.rememberRelay(ExportAction.DismissCancel),
      variant = ButtonVariant.Outline,
    )
    Button(
      text = Res.string.export_cancel_confirm,
      onClick = dispatcher.rememberRelay(ExportAction.ConfirmCancel),
      variant = ButtonVariant.Danger,
    )
  }
  Dialog(
    visible = step is Step.Failed,
    onDismiss = dispatcher.rememberRelay(ExportAction.Back),
    title = stringResource(Res.string.export_failed_title),
    body = (step as? Step.Failed)?.let { stringResource(it.error.reason()) },
  ) {
    Button(
      text = Res.string.export_failed_close,
      onClick = dispatcher.rememberRelay(ExportAction.Back),
      variant = ButtonVariant.Outline,
    )
    Button(
      text = Res.string.export_failed_retry,
      onClick = dispatcher.rememberRelay(ExportAction.Retry),
    )
  }
}

@Composable
private fun Labelled(
  label: StringResource,
  content: @Composable () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    horizontalAlignment = Alignment.Start,
  ) {
    Text(label, style = Theme.typography.label)
    content()
  }
}

@Composable
private fun sizeText(bytes: Long?): String {
  if (bytes == null) return stringResource(Res.string.export_size_unknown)
  val megabytes = (bytes / BytesPerMegabyte).coerceAtLeast(1L)
  if (megabytes < MegabytesPerGigabyte) return stringResource(Res.string.export_size_megabytes, megabytes.toInt())
  val tenths = megabytes * TenthsPerWhole / MegabytesPerGigabyte
  return stringResource(
    Res.string.export_size_gigabytes,
    (tenths / TenthsPerWhole).toInt(),
    (tenths % TenthsPerWhole).toInt(),
  )
}

@Composable
private fun remainingText(remaining: Duration): String {
  val seconds = remaining.inWholeSeconds.coerceAtLeast(0L)
  return if (seconds < SecondsPerMinute) {
    stringResource(Res.string.export_progress_seconds_left, seconds.toInt())
  } else {
    stringResource(
      Res.string.export_progress_minutes_left,
      ((seconds + SecondsPerMinute - 1) / SecondsPerMinute).toInt(),
    )
  }
}

private fun MediaError.reason() =
  when (this) {
    MediaError.Unreadable -> Res.string.export_failed_unreadable
    MediaError.Unsupported -> Res.string.export_failed_unsupported
    MediaError.NoSpace -> Res.string.export_failed_no_space
    MediaError.Interrupted -> Res.string.export_failed_interrupted
    MediaError.Busy -> Res.string.export_failed_busy
    is MediaError.Unknown -> Res.string.export_failed_unknown
  }

package com.pocketvcr.feature.export.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.Destination
import com.pocketvcr.core.platform.media.ExportQuality
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.feature.export.ui.ExportAction
import com.pocketvcr.feature.export.ui.ExportModel.Choices
import com.pocketvcr.feature.export.ui.ExportModel.Step
import com.pocketvcr.feature.export.ui.TextChoice
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_busy
import com.pocketvcr.resources.export_cancel
import com.pocketvcr.resources.export_cancel_body
import com.pocketvcr.resources.export_cancel_confirm
import com.pocketvcr.resources.export_cancel_keep
import com.pocketvcr.resources.export_cancel_title
import com.pocketvcr.resources.export_close
import com.pocketvcr.resources.export_failed_busy
import com.pocketvcr.resources.export_failed_close
import com.pocketvcr.resources.export_failed_interrupted
import com.pocketvcr.resources.export_failed_no_space
import com.pocketvcr.resources.export_failed_retry
import com.pocketvcr.resources.export_failed_title
import com.pocketvcr.resources.export_failed_unknown
import com.pocketvcr.resources.export_failed_unreadable
import com.pocketvcr.resources.export_failed_unsupported
import com.pocketvcr.resources.export_leave_note
import com.pocketvcr.resources.export_picture
import com.pocketvcr.resources.export_picture_cropped
import com.pocketvcr.resources.export_picture_note
import com.pocketvcr.resources.export_picture_original
import com.pocketvcr.resources.export_progress_description
import com.pocketvcr.resources.export_progress_minutes_left
import com.pocketvcr.resources.export_progress_percent
import com.pocketvcr.resources.export_progress_seconds_left
import com.pocketvcr.resources.export_quality
import com.pocketvcr.resources.export_quality_option
import com.pocketvcr.resources.export_save_file
import com.pocketvcr.resources.export_save_gallery
import com.pocketvcr.resources.export_save_share
import com.pocketvcr.resources.export_size
import com.pocketvcr.resources.export_size_gigabytes
import com.pocketvcr.resources.export_size_megabytes
import com.pocketvcr.resources.export_size_short
import com.pocketvcr.resources.export_size_unknown
import com.pocketvcr.resources.export_start
import com.pocketvcr.resources.export_text
import com.pocketvcr.resources.export_text_date
import com.pocketvcr.resources.export_text_none
import com.pocketvcr.resources.export_text_play
import com.pocketvcr.resources.export_watermark
import com.pocketvcr.resources.export_watermark_on
import com.pocketvcr.ui.TestTags
import com.pocketvcr.ui.components.MemberChip
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Dialog
import com.pocketvcr.ui.kit.ProgressBar
import com.pocketvcr.ui.kit.RadioGroup
import com.pocketvcr.ui.kit.SegmentedControl
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val PercentOfFraction = 100
private const val PreviewWidthShare = 0.45f
private const val BytesPerMegabyte = 1_000_000L
private const val MegabytesPerGigabyte = 1_000L
private const val TenthsPerWhole = 10L
private const val SecondsPerMinute = 60L

/**
 * The content of the step, which sits straight on the ground. Without [preview] the options
 * leave the preview out, for a layout that shows it somewhere else.
 */
@Composable
internal fun ExportStepContent(
  step: Step,
  destinations: List<Destination>,
  dispatcher: Dispatcher<ExportAction>,
  modifier: Modifier = Modifier,
  preview: Boolean = true,
) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg)) {
    when (step) {
      is Step.Options -> OptionsContent(step, preview, dispatcher)
      is Step.Progress -> ProgressContent(step)
      is Step.Done -> DoneContent(step, destinations, dispatcher)
      is Step.Failed -> Unit
    }
  }
}

@Composable
private fun OptionsContent(
  step: Step.Options,
  preview: Boolean,
  dispatcher: Dispatcher<ExportAction>,
) {
  Labelled(Res.string.export_text) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (preview) ExportPreview(step.preview, Modifier.weight(PreviewWidthShare))
      RadioGroup(
        value = step.text,
        onValueChange = { dispatcher(ExportAction.SetOnScreenText(it)) },
        options = TextChoice.entries,
        modifier = Modifier.weight(if (preview) 1f - PreviewWidthShare else 1f),
        contentDescription = stringResource(Res.string.export_text),
        label = { stringResource(it.label()) },
      )
    }
  }
  Labelled(Res.string.export_quality) {
    SegmentedControl(
      value = step.quality,
      onValueChange = { dispatcher(ExportAction.SetQuality(it)) },
      options = step.offered,
      modifier = Modifier.fillMaxWidth(),
      locked = step.locked,
      onLockedClick = { dispatcher(ExportAction.SetQuality(it)) },
      trailing = { if (it in step.locked) MemberChip() },
      label = { stringResource(Res.string.export_quality_option, it.heightPx) },
    )
  }
  Column {
    if (step.watermarked) {
      OptionRow(Res.string.export_watermark, onClick = dispatcher.rememberRelay(ExportAction.AskAboutWatermark)) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(Res.string.export_watermark_on)
          MemberChip()
        }
      }
    }
    OptionRow(Res.string.export_picture) {
      Text(
        if (step.shape ==
          PictureShape.Original
        ) {
          Res.string.export_picture_original
        } else {
          Res.string.export_picture_cropped
        },
      )
      Text(Res.string.export_picture_note, color = Theme.colors.contentMuted, style = Theme.typography.caption)
    }
    OptionRow(Res.string.export_size) {
      val short = step.enoughSpace == false
      Text(
        text = if (short) stringResource(Res.string.export_size_short) else sizeText(step.estimateBytes),
        color = if (short) Theme.colors.danger else Theme.colors.content,
      )
    }
  }
  if (step.anotherTapeExporting) {
    Text(Res.string.export_busy, color = Theme.colors.contentMuted, style = Theme.typography.body)
  }
}

@Composable
private fun ProgressContent(step: Step.Progress) {
  val percent = (step.fraction.coerceIn(0f, 1f) * PercentOfFraction).toInt()
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
      Text(
        stringResource(Res.string.export_progress_percent, percent),
        modifier = Modifier.weight(1f).alignByBaseline(),
        style = Theme.typography.display,
      )
      step.remaining?.let {
        Text(remainingText(it), modifier = Modifier.alignByBaseline(), color = Theme.colors.contentMuted)
      }
    }
    ProgressBar(
      progress = step.fraction,
      contentDescription = stringResource(Res.string.export_progress_description),
    )
    ChoiceChips(step.choices)
  }
  Text(Res.string.export_leave_note, color = Theme.colors.contentMuted)
}

@Composable
private fun DoneContent(
  step: Step.Done,
  destinations: List<Destination>,
  dispatcher: Dispatcher<ExportAction>,
) {
  ChoiceChips(step.choices)
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
    destinations.forEachIndexed { index, destination ->
      val first = index == 0
      Button(
        text = destination.label(),
        onClick = { dispatcher(ExportAction.Save(destination)) },
        variant = if (first) ButtonVariant.Primary else ButtonVariant.Outline,
        size = if (first) ButtonSize.Large else ButtonSize.Medium,
        fullWidth = true,
        leadingIcon = destination.icon(),
      )
    }
  }
}

/** The choices the copy was made with, as outlined chips. */
@Composable
private fun ChoiceChips(choices: Choices) {
  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    Chip(stringResource(Res.string.export_quality_option, choices.quality.heightPx))
    Chip(stringResource(choices.text.label()))
    choices.estimateBytes?.let { Chip(sizeText(it)) }
  }
}

@Composable
private fun Chip(text: String) {
  Tag(text = text, color = Color.Transparent, style = Theme.typography.caption)
}

private fun TextChoice.label(): StringResource =
  when (this) {
    TextChoice.Off -> Res.string.export_text_none
    TextChoice.PlayAndCounter -> Res.string.export_text_play
    TextChoice.DateStamp -> Res.string.export_text_date
  }

private fun Destination.label(): StringResource =
  when (this) {
    Destination.Gallery -> Res.string.export_save_gallery
    Destination.File -> Res.string.export_save_file
    Destination.Share -> Res.string.export_save_share
  }

private fun Destination.icon(): ImageVector =
  when (this) {
    Destination.Gallery -> Icons.Save
    Destination.File -> Icons.File
    Destination.Share -> Icons.Share
  }

/** The step's bottom button, which is fixed at the bottom of the screen. */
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
        variant = ButtonVariant.Outline,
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
  confirmCancel: Boolean,
  failure: MediaError?,
  dispatcher: Dispatcher<ExportAction>,
) {
  Dialog(
    visible = confirmCancel,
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
    visible = failure != null,
    onDismiss = dispatcher.rememberRelay(ExportAction.Back),
    title = stringResource(Res.string.export_failed_title),
    body = failure?.let { stringResource(it.reason()) },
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
  ) {
    Text(label, color = Theme.colors.primaryText, style = Theme.typography.label)
    content()
  }
}

/** A read-only line: its [label] at the start and its [value] lines at the end, under a dividing line. */
@Composable
private fun OptionRow(
  label: StringResource,
  onClick: (() -> Unit)? = null,
  value: @Composable () -> Unit,
) {
  Separator(color = Theme.colors.surface)
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
        .padding(vertical = Theme.spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
  ) {
    Text(label, modifier = Modifier.weight(1f), style = Theme.typography.label)
    Column(horizontalAlignment = Alignment.End) { value() }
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

private val PreviewChoices = Choices(ExportQuality.P1080, TextChoice.PlayAndCounter, estimateBytes = 412_000_000L)

private fun previewOptions(
  enoughSpace: Boolean? = true,
  anotherTapeExporting: Boolean = false,
  locked: Set<ExportQuality> = emptySet(),
) = Step.Options(
  quality = if (locked.isEmpty()) ExportQuality.P1080 else ExportQuality.P720,
  shape = PictureShape.Original,
  offered = ExportQuality.entries,
  locked = locked,
  watermarked = locked.isNotEmpty(),
  text = TextChoice.PlayAndCounter,
  preview = null,
  estimateBytes = 412_000_000L,
  enoughSpace = enoughSpace,
  anotherTapeExporting = anotherTapeExporting,
)

private class StepProvider : PreviewParameterProvider<Step> {
  override val values =
    sequenceOf(
      previewOptions(),
      previewOptions(enoughSpace = false),
      previewOptions(locked = setOf(ExportQuality.P1080)),
      previewOptions(anotherTapeExporting = true),
      Step.Progress(fraction = 0.42f, remaining = 3.minutes, confirmCancel = false, choices = PreviewChoices),
      Step.Progress(fraction = 0.97f, remaining = 20.seconds, confirmCancel = false, choices = PreviewChoices),
      Step.Done(output = VideoRef.File("summer-1994.mp4"), name = "summer-1994", choices = PreviewChoices),
    )
}

@Preview
@Composable
private fun ExportStepContentPreview(
  @PreviewParameter(StepProvider::class) step: Step,
) {
  Theme(ground = Ground.Night) {
    ExportStepContent(
      step = step,
      destinations = Destination.entries,
      dispatcher = {},
      modifier = Modifier.background(Theme.colors.ground).padding(Theme.spacing.md),
    )
  }
}

@Preview
@Composable
private fun StepButtonPreview(
  @PreviewParameter(StepProvider::class) step: Step,
) {
  Theme(ground = Ground.Night) {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      StepButton(step = step, dispatcher = {})
    }
  }
}

private class ExportFailureProvider : PreviewParameterProvider<MediaError?> {
  override val values = sequenceOf(null, MediaError.NoSpace, MediaError.Interrupted)
}

/** With no failure it shows the cancel question. */
@Preview
@Composable
private fun ExportDialogsPreview(
  @PreviewParameter(ExportFailureProvider::class) failure: MediaError?,
) {
  Theme(ground = Ground.Night) {
    Box(Modifier.fillMaxSize().background(Theme.colors.ground)) {
      ExportDialogs(confirmCancel = failure == null, failure = failure, dispatcher = {})
    }
  }
}

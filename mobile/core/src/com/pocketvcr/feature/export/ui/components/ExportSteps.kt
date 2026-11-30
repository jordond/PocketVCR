package com.pocketvcr.feature.export.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.platform.export.GalleryName
import com.pocketvcr.core.platform.export.SaveDestination
import com.pocketvcr.core.platform.export.galleryName
import com.pocketvcr.core.platform.share.StoryLimit
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.feedback.ProgressBar
import com.pocketvcr.designsystem.kit.input.RadioGroup
import com.pocketvcr.designsystem.kit.input.SegmentedControl
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.LocalMotionFrozen
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.export.ui.CopyOffer
import com.pocketvcr.feature.export.ui.ExportAction
import com.pocketvcr.feature.export.ui.ExportContents
import com.pocketvcr.feature.export.ui.ExportStep
import com.pocketvcr.feature.export.ui.TextChoice
import com.pocketvcr.feature.export.ui.previewChoices
import com.pocketvcr.feature.export.ui.previewDone
import com.pocketvcr.feature.export.ui.previewOptions
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_all_missing
import com.pocketvcr.resources.export_busy
import com.pocketvcr.resources.export_cancel
import com.pocketvcr.resources.export_close
import com.pocketvcr.resources.export_dates
import com.pocketvcr.resources.export_download
import com.pocketvcr.resources.export_leave_note
import com.pocketvcr.resources.export_missing
import com.pocketvcr.resources.export_output
import com.pocketvcr.resources.export_output_unknown
import com.pocketvcr.resources.export_progress_description
import com.pocketvcr.resources.export_progress_minutes_left
import com.pocketvcr.resources.export_progress_percent
import com.pocketvcr.resources.export_progress_seconds_left
import com.pocketvcr.resources.export_quality
import com.pocketvcr.resources.export_quality_option
import com.pocketvcr.resources.export_save_camera_roll
import com.pocketvcr.resources.export_save_file
import com.pocketvcr.resources.export_save_file_short
import com.pocketvcr.resources.export_save_gallery
import com.pocketvcr.resources.export_save_share
import com.pocketvcr.resources.export_save_story
import com.pocketvcr.resources.export_saved_camera_roll
import com.pocketvcr.resources.export_saved_gallery
import com.pocketvcr.resources.export_size_short
import com.pocketvcr.resources.export_start
import com.pocketvcr.resources.export_story_too_large
import com.pocketvcr.resources.export_story_too_long
import com.pocketvcr.resources.export_text
import com.pocketvcr.resources.export_videos
import com.pocketvcr.resources.export_videos_value
import com.pocketvcr.resources.export_waiting
import com.pocketvcr.resources.export_watermark
import com.pocketvcr.resources.export_watermark_on
import com.pocketvcr.resources.picture_shape
import com.pocketvcr.resources.segment_members_only
import com.pocketvcr.ui.TestTags
import com.pocketvcr.ui.membership.MemberChip
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val PercentOfFraction = 100
private const val BytesPerMegabyte = 1_000_000L

private const val SecondsPerMinute = 60L

/**
 * Without [preview] the options leave the preview out and the done step the copy's frame and [tapeName], for a layout
 * that shows them somewhere else. [gallery] is the platform's name for the gallery.
 */
@Composable
internal fun ExportStepContent(
  step: ExportStep,
  destinations: List<SaveDestination>,
  dispatcher: Dispatcher<ExportAction>,
  modifier: Modifier = Modifier,
  preview: Boolean = true,
  tapeName: String? = null,
  gallery: GalleryName = galleryName,
) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg)) {
    when (step) {
      is ExportStep.Options -> OptionsContent(step, preview, dispatcher)
      is ExportStep.Progress -> ProgressContent(step, rows = !preview)
      is ExportStep.Done -> DoneContent(step, destinations, tapeName.takeIf { preview }, gallery, dispatcher)
      is ExportStep.Failed -> Unit
    }
  }
}

@Composable
private fun OptionsContent(
  step: ExportStep.Options,
  preview: Boolean,
  dispatcher: Dispatcher<ExportAction>,
) {
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
    if (preview) ExportPreviewStage(step.preview, step.aspect)
    OutputLine(step)
  }
  ChoiceLine(Res.string.picture_shape) {
    ShapePicker(
      value = step.shape,
      onValueChange = { dispatcher(ExportAction.SetShape(it)) },
      // The tape's own shape is its frame's, which is the copy's while no other is picked.
      own = step.own,
    )
  }
  ChoiceLine(Res.string.export_text) {
    RadioGroup(
      value = step.text,
      onValueChange = { dispatcher(ExportAction.SetOnScreenText(it)) },
      options = TextChoice.entries,
      modifier = Modifier.fillMaxWidth(),
      contentDescription = stringResource(Res.string.export_text),
      label = { stringResource(it.label()) },
    )
    if (step.contents != null) {
      Text(Res.string.export_dates, color = Theme.colors.contentMuted, style = Theme.typography.caption)
    }
  }
  // With one quality to have, as where the store is closed, it is a line, not a control.
  val oneQuality = step.offered.singleOrNull()
  if (oneQuality == null) {
    ChoiceLine(Res.string.export_quality) {
      SegmentedControl(
        value = step.quality,
        onValueChange = { dispatcher(ExportAction.SetQuality(it)) },
        options = step.offered,
        modifier = Modifier.fillMaxWidth(),
        locked = step.locked,
        onLockedClick = { dispatcher(ExportAction.SetQuality(it)) },
        lockedDescription = { stringResource(Res.string.segment_members_only, it) },
        trailing = { if (it in step.locked) MemberChip() },
        label = { stringResource(Res.string.export_quality_option, it.heightPx) },
      )
    }
  }
  Column {
    if (oneQuality != null) {
      OptionRow(Res.string.export_quality) {
        Text(stringResource(Res.string.export_quality_option, oneQuality.heightPx))
      }
    }
    if (step.askAboutWatermark) {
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
    step.contents?.let { contents ->
      OptionRow(Res.string.export_videos) {
        Text(stringResource(Res.string.export_videos_value, contents.videos))
      }
    }
  }
  step.contents?.takeIf { it.gone > 0 }?.let {
    Text(
      pluralStringResource(Res.plurals.export_missing, it.gone, it.gone),
      color = Theme.colors.danger,
      style = Theme.typography.label,
    )
  }
  if (step.allGone) Text(Res.string.export_all_missing, color = Theme.colors.danger, style = Theme.typography.body)
  if (step.anotherTapeExporting) {
    Text(Res.string.export_busy, color = Theme.colors.contentMuted, style = Theme.typography.body)
  }
}

// The copy's size in pixels and the room it should take, or that there is not the room.
@Composable
private fun OutputLine(step: ExportStep.Options) {
  val short = step.enoughSpace == false
  val output = step.output
  Text(
    text =
      when {
        short -> stringResource(Res.string.export_size_short)
        step.estimateBytes == null -> stringResource(Res.string.export_output_unknown, output.width, output.height)
        else -> stringResource(Res.string.export_output, output.width, output.height, sizeText(step.estimateBytes))
      },
    modifier = Modifier.fillMaxWidth(),
    color = if (short) Theme.colors.danger else Theme.colors.contentMuted,
    style = Theme.typography.caption,
    textAlign = TextAlign.Center,
  )
}

// With [rows], as in the second pane beside the two cassettes, the choices are lines and not chips.
@Composable
private fun ProgressContent(
  step: ExportStep.Progress,
  rows: Boolean,
) {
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
    if (step.waiting) Text(Res.string.export_waiting, color = Theme.colors.contentMuted)
    if (rows) ChoiceRows(step.choices) else ChoiceChips(step.choices)
  }
  Text(Res.string.export_leave_note, color = Theme.colors.contentMuted)
}

@Composable
private fun DoneContent(
  step: ExportStep.Done,
  destinations: List<SaveDestination>,
  tapeName: String?,
  gallery: GalleryName,
  dispatcher: Dispatcher<ExportAction>,
) {
  if (tapeName != null) CopyFrameStage(step.picture, step.aspect, step.length)
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
    if (tapeName != null) {
      Text(tapeName, style = Theme.typography.cardTitle, overflow = TextOverflow.Ellipsis, maxLines = 2)
    }
    ChoiceChips(step.choices)
  }
  SaveButtons(step, destinations, gallery, dispatcher)
  step.offer?.let { CopyOfferRow(it, onClick = dispatcher.rememberRelay(ExportAction.OpenOffer)) }
}

/**
 * Lays out what the platform offers and not fixed places: the first is the large one, and the rest sit two to a row.
 */
@Composable
private fun SaveButtons(
  step: ExportStep.Done,
  destinations: List<SaveDestination>,
  gallery: GalleryName,
  dispatcher: Dispatcher<ExportAction>,
) {
  val first = destinations.firstOrNull() ?: return
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
    val saved = step.saved && first == SaveDestination.Gallery
    Button(
      text = if (saved) gallery.saved else first.label(gallery, paired = false),
      onClick = { dispatcher(ExportAction.Save(first)) },
      modifier = Modifier.fillMaxWidth(),
      // Once it is in the gallery the button steps back, and can still save another.
      variant = if (saved) ButtonVariant.Outline else ButtonVariant.Primary,
      size = ButtonSize.Large,
      leadingIcon = if (saved) Icons.Check else first.icon(),
      elevation = if (saved) Theme.elevation.sm else Theme.elevation.none,
    )
    if (SaveDestination.Story in destinations) StoryButton(step.storyLimit, dispatcher)
    destinations.drop(1).filter { it != SaveDestination.Story }.chunked(2).forEach { row ->
      Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        row.forEach { destination ->
          Button(
            text = destination.label(gallery, paired = row.size > 1),
            onClick = { dispatcher(ExportAction.Save(destination)) },
            modifier = Modifier.weight(1f),
            variant = ButtonVariant.Outline,
            leadingIcon = destination.icon(),
          )
        }
      }
    }
  }
}

// A copy a story would not take keeps the button, off, with the reason under it.
@Composable
private fun StoryButton(
  limit: StoryLimit?,
  dispatcher: Dispatcher<ExportAction>,
) {
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
    Button(
      text = Res.string.export_save_story,
      onClick = { dispatcher(ExportAction.Save(SaveDestination.Story)) },
      modifier = Modifier.fillMaxWidth(),
      variant = ButtonVariant.Highlight,
      enabled = limit == null,
      leadingIcon = Icons.Story,
    )
    val reason =
      when (limit) {
        StoryLimit.TooLong -> {
          stringResource(Res.string.export_story_too_long, StoryLimit.LongestStory.inWholeSeconds.toInt())
        }
        StoryLimit.TooLarge -> {
          stringResource(
            Res.string.export_story_too_large,
            (StoryLimit.LargestStoryBytes / BytesPerMegabyte).toInt(),
          )
        }
        null -> {
          null
        }
      }
    if (reason != null) Text(reason, color = Theme.colors.contentMuted, style = Theme.typography.caption)
  }
}

private val GalleryName.save: StringResource
  get() =
    when (this) {
      GalleryName.Gallery -> Res.string.export_save_gallery
      GalleryName.CameraRoll -> Res.string.export_save_camera_roll
    }

private val GalleryName.saved: StringResource
  get() =
    when (this) {
      GalleryName.Gallery -> Res.string.export_saved_gallery
      GalleryName.CameraRoll -> Res.string.export_saved_camera_roll
    }

// [paired] is for a button that shares its row, which has room for fewer words.
private fun SaveDestination.label(
  gallery: GalleryName,
  paired: Boolean,
): StringResource =
  when (this) {
    SaveDestination.Gallery -> gallery.save
    SaveDestination.File -> if (paired) Res.string.export_save_file_short else Res.string.export_save_file
    SaveDestination.Share -> Res.string.export_save_share
    SaveDestination.Story -> Res.string.export_save_story
    SaveDestination.Download -> Res.string.export_download
  }

private fun SaveDestination.icon(): ImageVector =
  when (this) {
    SaveDestination.Gallery -> Icons.Save
    SaveDestination.File -> Icons.File
    SaveDestination.Share -> Icons.Share
    SaveDestination.Story -> Icons.Story
    SaveDestination.Download -> Icons.Save
  }

@Composable
internal fun StepButton(
  step: ExportStep,
  dispatcher: Dispatcher<ExportAction>,
  modifier: Modifier = Modifier,
) {
  when (step) {
    is ExportStep.Options -> {
      Button(
        text = Res.string.export_start,
        onClick = dispatcher.rememberRelay(ExportAction.Start),
        modifier = modifier.testTag(TestTags.ExportStart).fillMaxWidth(),
        size = ButtonSize.Large,
        enabled = step.canStart,
      )
    }
    is ExportStep.Progress -> {
      Button(
        text = Res.string.export_cancel,
        onClick = dispatcher.rememberRelay(ExportAction.AskCancel),
        modifier = modifier.fillMaxWidth(),
        variant = ButtonVariant.Outline,
      )
    }
    is ExportStep.Done -> {
      Button(
        text = Res.string.export_close,
        onClick = dispatcher.rememberRelay(ExportAction.Back),
        modifier = modifier.fillMaxWidth(),
        variant = ButtonVariant.Outline,
      )
    }
    is ExportStep.Failed -> {}
  }
}

@Composable
private fun remainingText(remaining: Duration): String {
  val seconds = remaining.inWholeSeconds.coerceAtLeast(0L)
  return if (seconds < SecondsPerMinute) {
    pluralStringResource(Res.plurals.export_progress_seconds_left, seconds.toInt(), seconds.toInt())
  } else {
    val minutes = ((seconds + SecondsPerMinute - 1) / SecondsPerMinute).toInt()
    pluralStringResource(Res.plurals.export_progress_minutes_left, minutes, minutes)
  }
}

private class StepProvider : PreviewParameterProvider<ExportStep> {
  override val values =
    sequenceOf(
      previewOptions(),
      // A guest where the store is closed: one quality, no lock, no watermark row.
      previewOptions(offered = ExportQuality.entries.take(1)),
      previewOptions(enoughSpace = false),
      previewOptions(locked = setOf(ExportQuality.P1080)),
      previewOptions(anotherTapeExporting = true),
      previewOptions(contents = ExportContents(videos = 4, of = 5, length = 10.minutes)),
      previewOptions(shape = PictureShape.Square),
      previewOptions(shape = PictureShape.Vertical),
      ExportStep.Progress(
        fraction = 0f,
        remaining = null,
        confirmCancel = false,
        waiting = true,
        choices = previewChoices(),
      ),
      ExportStep.Progress(fraction = 0.42f, remaining = 3.minutes, confirmCancel = false, choices = previewChoices()),
      ExportStep.Progress(fraction = 0.97f, remaining = 20.seconds, confirmCancel = false, choices = previewChoices()),
      previewDone(offer = null),
      previewDone(saved = true),
      previewDone(shape = PictureShape.Vertical),
      previewDone(CopyOffer(StoreTarget.Card, DisplayPrice("USD 4.99"), member = false)),
      previewDone(CopyOffer(StoreTarget.OwnTheStore, DisplayPrice("USD 14.99"), member = true)),
      previewDone(CopyOffer(StoreTarget.Card, price = null, member = false)),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ExportStepContentPreview(
  @PreviewParameter(StepProvider::class) step: ExportStep,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    ExportStepContent(
      step = step,
      destinations = SaveDestination.entries,
      dispatcher = {},
      tapeName = "Summer at the lake, 1994",
    )
  }
}

private class PreviewDone(
  val destinations: List<SaveDestination>,
  val gallery: GalleryName = GalleryName.Gallery,
  val saved: Boolean = false,
  val storyLimit: StoryLimit? = null,
  val offer: CopyOffer? = null,
)

// What each platform offers: a phone, the desktop and the web.
private class DoneProvider : PreviewParameterProvider<PreviewDone> {
  private val phone = listOf(SaveDestination.Gallery, SaveDestination.File, SaveDestination.Share)
  private val withStory =
    listOf(SaveDestination.Gallery, SaveDestination.Story, SaveDestination.File, SaveDestination.Share)
  private val offer = CopyOffer(StoreTarget.Card, DisplayPrice("USD 4.99"), member = false)

  override val values =
    sequenceOf(
      PreviewDone(withStory),
      PreviewDone(withStory, GalleryName.CameraRoll, offer = offer),
      PreviewDone(withStory, storyLimit = StoryLimit.TooLong),
      PreviewDone(withStory, storyLimit = StoryLimit.TooLarge),
      PreviewDone(phone, offer = offer),
      PreviewDone(phone),
      PreviewDone(phone, GalleryName.CameraRoll),
      PreviewDone(phone, GalleryName.CameraRoll, saved = true),
      PreviewDone(phone, saved = true),
      PreviewDone(listOf(SaveDestination.Gallery, SaveDestination.File)),
      PreviewDone(listOf(SaveDestination.Download)),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun DoneContentPreview(
  @PreviewParameter(DoneProvider::class) done: PreviewDone,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    CompositionLocalProvider(LocalMotionFrozen provides true) {
      ExportStepContent(
        step = previewDone(offer = done.offer, saved = done.saved, storyLimit = done.storyLimit),
        destinations = done.destinations,
        dispatcher = {},
        modifier = Modifier.padding(Theme.spacing.lg),
        tapeName = "Summer at the lake, 1994",
        gallery = done.gallery,
      )
    }
  }
}

@LargeTextPreview
@Composable
private fun DoneContentLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    ExportStepContent(
      step = previewDone(),
      destinations = listOf(SaveDestination.Gallery, SaveDestination.File, SaveDestination.Share),
      dispatcher = {},
      modifier = Modifier.padding(Theme.spacing.md),
      tapeName = "Summer at the lake, 1994",
      gallery = GalleryName.CameraRoll,
    )
  }
}

@LargeTextPreview
@Composable
private fun ExportStepContentLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    ExportStepContent(
      step = previewOptions(),
      destinations = SaveDestination.entries,
      dispatcher = {},
      modifier = Modifier.padding(Theme.spacing.md),
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun StepButtonPreview(
  @PreviewParameter(StepProvider::class) step: ExportStep,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    Box {
      StepButton(step = step, dispatcher = {})
    }
  }
}

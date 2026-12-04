package com.pocketvcr.feature.export.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.platform.export.GalleryName
import com.pocketvcr.core.platform.export.SaveDestination
import com.pocketvcr.core.platform.share.StoryLimit
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.export.ui.ExportAction
import com.pocketvcr.feature.export.ui.ExportChoices
import com.pocketvcr.feature.export.ui.ExportStep
import com.pocketvcr.feature.export.ui.previewChoices
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_download
import com.pocketvcr.resources.export_save_camera_roll
import com.pocketvcr.resources.export_save_file
import com.pocketvcr.resources.export_save_file_short
import com.pocketvcr.resources.export_save_gallery
import com.pocketvcr.resources.export_save_share
import com.pocketvcr.resources.export_save_story
import com.pocketvcr.resources.export_saved_camera_roll
import com.pocketvcr.resources.export_saved_gallery
import com.pocketvcr.resources.export_story_too_large
import com.pocketvcr.resources.export_story_too_long
import com.pocketvcr.resources.export_story_too_sharp
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val BytesPerMegabyte = 1_000_000L

/**
 * Shows the finished copy and where it can go. Without [hero] it leaves out the copy's frame and the caption under
 * it, for a layout that shows them somewhere else.
 */
@Composable
internal fun DoneContent(
  step: ExportStep.Done,
  destinations: List<SaveDestination>,
  tapeName: String,
  hero: Boolean,
  gallery: GalleryName,
  dispatcher: Dispatcher<ExportAction>,
  stage: Dp = Theme.sizes.exportStage,
) {
  if (hero) {
    CopyFrameStage(step.picture, step.aspect, step.length, height = stage)
    CopyCaption(tapeName, step.choices)
  }
  SaveButtons(step, destinations, gallery, dispatcher)
  step.offer?.let { CopyOfferRow(it, onClick = dispatcher.rememberRelay(ExportAction.OpenOffer)) }
}

/**
 * Names the copy's tape and lists the choices it was made with. [centred] puts both in the middle, as under the frame
 * in the first of two panes.
 */
@Composable
internal fun CopyCaption(
  name: String,
  choices: ExportChoices,
  modifier: Modifier = Modifier,
  centred: Boolean = false,
) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start,
  ) {
    Text(
      name,
      style = Theme.typography.cardTitle,
      textAlign = if (centred) TextAlign.Center else TextAlign.Unspecified,
      overflow = TextOverflow.Ellipsis,
      maxLines = 2,
    )
    ChoiceChips(choices, centred = centred)
  }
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
        StoryLimit.TooSharp -> {
          stringResource(Res.string.export_story_too_sharp, StoryLimit.TallestStoryPx)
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

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun CopyCaptionPreview() {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    CopyCaption("Summer at the lake, 1994", previewChoices())
  }
}

// Narrow, so the chips wrap and each line is seen in the middle.
@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun CopyCaptionCentredPreview() {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    CopyCaption("Summer at the lake, 1994", previewChoices(), Modifier.fillMaxWidth(), centred = true)
  }
}

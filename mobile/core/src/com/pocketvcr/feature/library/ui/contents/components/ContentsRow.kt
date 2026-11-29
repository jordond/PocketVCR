package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.feedback.ProgressBar
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.LocalColors
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.ContentsSample
import com.pocketvcr.feature.library.ui.contents.TapeContentsAction
import com.pocketvcr.feature.library.ui.contentsState
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_action_choose_photos
import com.pocketvcr.resources.contents_action_down
import com.pocketvcr.resources.contents_action_down_description
import com.pocketvcr.resources.contents_action_ok
import com.pocketvcr.resources.contents_action_retry
import com.pocketvcr.resources.contents_action_take_off
import com.pocketvcr.resources.contents_action_trim
import com.pocketvcr.resources.contents_action_up
import com.pocketvcr.resources.contents_action_up_description
import com.pocketvcr.resources.contents_note_failed
import com.pocketvcr.resources.contents_note_gone
import com.pocketvcr.resources.contents_note_making
import com.pocketvcr.resources.contents_note_only
import com.pocketvcr.resources.contents_note_outside
import com.pocketvcr.resources.contents_note_stopped
import com.pocketvcr.resources.contents_note_uncopied
import com.pocketvcr.resources.contents_note_unfit
import com.pocketvcr.resources.contents_note_waiting
import com.pocketvcr.resources.contents_order_mark
import com.pocketvcr.resources.contents_progress
import com.pocketvcr.resources.contents_row_at
import com.pocketvcr.resources.contents_row_part
import com.pocketvcr.resources.contents_tag_failed
import com.pocketvcr.resources.contents_tag_stopped
import com.pocketvcr.resources.contents_tag_trimmed
import com.pocketvcr.resources.contents_tag_uncopied
import com.pocketvcr.resources.contents_tag_unfit
import com.pocketvcr.resources.tape_missing
import com.pocketvcr.ui.contents.ContentsEntry
import com.pocketvcr.ui.contents.RowAction
import com.pocketvcr.ui.contents.RowKind
import com.pocketvcr.ui.contents.RowNote
import com.pocketvcr.ui.contents.RowTag
import com.pocketvcr.ui.contents.markKind
import com.pocketvcr.ui.contents.noteKinds
import com.pocketvcr.ui.contents.tagKind
import com.pocketvcr.ui.copy.clock
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.toTapeDate
import com.pocketvcr.ui.sleeve.MissingPicture
import com.pocketvcr.ui.sleeve.OrderMark
import com.pocketvcr.ui.sleeve.PictureThumb
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

/**
 * Puts the row's actions as words under it, so nothing needs a drag. [index] is its place among
 * [videos], which says whether Up and Down have anywhere to go. [handle] is the drag the screen puts
 * on the handle.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ContentsRow(
  entry: ContentsEntry,
  index: Int,
  videos: Int,
  picture: ImageBitmap?,
  zone: TimeZone,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
  lifted: Boolean = false,
  handle: Modifier = Modifier,
) {
  val colors = Theme.colors
  val only = videos == 1
  val raise =
    animateFloatAsState(
      targetValue = if (lifted) 1f else 0f,
      animationSpec = if (LocalReducedMotion.current) snap() else Motion.Clunk,
      label = "RowLift",
    )
  val lift =
    Modifier
      .raisedOnShadow(Theme.elevation.md, colors.shadow) { raise.value }
      .then(
        if (lifted) {
          Modifier.background(colors.highlight).border(Theme.borders.regular, colors.outline)
        } else {
          Modifier
        },
      )
  // The highlight colour is under the whole row, so its muted text takes the ink too.
  val onLift = if (lifted) colors.copy(content = colors.onHighlight, contentMuted = colors.onHighlight) else colors
  val number = entry.number?.let { stringResource(Res.string.contents_order_mark, it) }
  CompositionLocalProvider(LocalColors provides onLift) {
    Column(modifier.then(lift)) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = Theme.sizes.contentsRow)
            .padding(start = Theme.spacing.sm, top = Theme.spacing.xs, bottom = Theme.spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier =
            Modifier.weight(1f).semantics(mergeDescendants = true) {
              if (number !=
                null
              ) {
                text = AnnotatedString(number)
              }
            },
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OrderMark(entry.markKind())
          PictureThumb(
            picture = picture.takeIf { entry.kind != RowKind.Gone },
            colorFilter = if (entry.kind == RowKind.Plays) null else MissingPicture,
          )
          Words(entry, only, zone, Modifier.weight(1f))
        }
        if (entry.canDrag(videos)) {
          // Up and Down do what the drag does, so a screen reader is not shown a control it cannot use.
          Box(
            modifier = Modifier.size(Theme.sizes.controlSmall).then(handle).clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.DragHandle, size = Theme.sizes.iconMedium)
          }
        }
      }
      FlowRow(
        modifier = Modifier.fillMaxWidth().padding(start = Theme.spacing.sm, end = Theme.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
      ) {
        Actions(entry, index, videos, dispatcher)
      }
    }
  }
}

@Composable
private fun Words(
  entry: ContentsEntry,
  only: Boolean,
  zone: TimeZone,
  modifier: Modifier = Modifier,
) {
  val colors = Theme.colors
  val caption = Theme.typography.caption
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs / 2)) {
    entry.recordedAt?.let { Text(it.toTapeDate(zone).date(), style = Theme.typography.label) }
    entry.tagKind?.let { tag ->
      Tag(
        text = tag.text(),
        color = if (tag.danger) colors.danger else colors.surface,
        style = caption,
      )
    }
    if (entry.plays) Text(entry.lengthText(), style = caption)
    entry.start?.let {
      Text(stringResource(Res.string.contents_row_at, it.clock()), color = colors.contentMuted, style = caption)
    }
    if (entry.kind == RowKind.Preparing && entry.progress != null) {
      ProgressBar(
        progress = entry.progress,
        contentDescription = stringResource(Res.string.contents_progress),
        thin = true,
      )
    }
    entry.noteKinds(only).forEach { note ->
      Text(note.text(), color = if (note.danger) colors.danger else colors.contentMuted, style = caption)
    }
  }
}

private fun Modifier.raisedOnShadow(
  elevation: Dp,
  color: Color,
  raise: () -> Float,
): Modifier =
  drawBehind {
    val distance = elevation.toPx() * raise()
    if (distance > 0f) {
      translate(left = distance, top = distance) { drawRect(color, size = size) }
    }
  }

@Composable
private fun RowTag.text(): String =
  stringResource(
    when (this) {
      RowTag.Failed -> Res.string.contents_tag_failed
      RowTag.Uncopied -> Res.string.contents_tag_uncopied
      RowTag.Stopped -> Res.string.contents_tag_stopped
      RowTag.Missing -> Res.string.tape_missing
      RowTag.Unfit -> Res.string.contents_tag_unfit
      RowTag.Trimmed -> Res.string.contents_tag_trimmed
    },
  )

@Composable
private fun ContentsEntry.lengthText(): String =
  if (trimmed) {
    stringResource(Res.string.contents_row_part, length.clock(), sourceLength.clock())
  } else {
    length.clock()
  }

@Composable
private fun RowNote.text(): String =
  stringResource(
    when (this) {
      RowNote.Failed -> Res.string.contents_note_failed
      RowNote.Uncopied -> Res.string.contents_note_uncopied
      RowNote.Stopped -> Res.string.contents_note_stopped
      RowNote.Outside -> Res.string.contents_note_outside
      RowNote.Gone -> Res.string.contents_note_gone
      RowNote.Making -> Res.string.contents_note_making
      RowNote.Waiting -> Res.string.contents_note_waiting
      RowNote.Unfit -> Res.string.contents_note_unfit
      RowNote.Only -> Res.string.contents_note_only
    },
  )

@Composable
private fun Actions(
  entry: ContentsEntry,
  index: Int,
  videos: Int,
  dispatcher: Dispatcher<TapeContentsAction>,
) {
  if (entry.kind == RowKind.Failed) {
    RowAction(
      stringResource(Res.string.contents_action_ok),
      onClick = { dispatcher(TapeContentsAction.Dismiss(entry.id)) },
    )
    return
  }
  if (entry.canRetry) {
    RowAction(
      stringResource(Res.string.contents_action_retry),
      onClick = { dispatcher(TapeContentsAction.Retry(entry.id)) },
    )
  } else if (entry.kind != RowKind.Gone) {
    RowAction(
      stringResource(Res.string.contents_action_trim),
      onClick = { dispatcher(TapeContentsAction.Trim(entry.id)) },
      enabled = entry.canTrim,
    )
    RowAction(
      stringResource(Res.string.contents_action_up),
      onClick = { dispatcher(TapeContentsAction.Move(entry.id, index - 1)) },
      icon = Icons.ArrowUp,
      enabled = entry.plays && index > 0,
      description = stringResource(Res.string.contents_action_up_description),
    )
    RowAction(
      stringResource(Res.string.contents_action_down),
      onClick = { dispatcher(TapeContentsAction.Move(entry.id, index + 1)) },
      icon = Icons.ArrowDown,
      enabled = entry.plays && index < videos - 1,
      description = stringResource(Res.string.contents_action_down_description),
    )
  } else if (entry.outside) {
    RowAction(
      stringResource(Res.string.contents_action_choose_photos),
      onClick = { dispatcher(TapeContentsAction.ChoosePhotos) },
    )
  }
  RowAction(
    stringResource(Res.string.contents_action_take_off),
    onClick = { dispatcher(TapeContentsAction.TakeOff(entry.id)) },
    enabled = videos > 1,
  )
}

// The rows of each sample. Moved holds its second row lifted, as the design's dragging board does.
private class ContentsRowProvider : PreviewParameterProvider<ContentsSample> {
  override val values =
    sequenceOf(
      ContentsSample.Several,
      ContentsSample.Moved,
      ContentsSample.Trimmed,
      ContentsSample.Unfit,
      ContentsSample.Preparing,
      ContentsSample.Uncopied,
      ContentsSample.Stopped,
      ContentsSample.Gone,
      ContentsSample.Limited,
    )
}

@Composable
private fun PreviewRows(sample: ContentsSample) {
  val state = contentsState(sample)
  Column(Modifier.background(Theme.colors.surface).padding(Theme.spacing.md).fillMaxWidth()) {
    state.rows.take(4).forEachIndexed { index, entry ->
      ContentsRow(
        entry = entry,
        index = index,
        videos = state.videos,
        picture = null,
        zone = TimeZone.UTC,
        dispatcher = {},
        lifted = sample == ContentsSample.Moved && index == 1,
      )
    }
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ContentsRowPreview(
  @PreviewParameter(ContentsRowProvider::class) sample: ContentsSample,
) {
  PreviewTheme(fillWindow = false) { PreviewRows(sample) }
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun ContentsRowSmallPreview() {
  PreviewTheme(fillWindow = false) { PreviewRows(ContentsSample.Uncopied) }
}

@LargeTextPreview
@Composable
private fun ContentsRowLargeTextPreview() {
  PreviewTheme(fillWindow = false) { PreviewRows(ContentsSample.Preparing) }
}

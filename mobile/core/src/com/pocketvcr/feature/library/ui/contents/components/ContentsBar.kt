package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.button.IconButton
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.kit.foundation.pressIntoShadow
import com.pocketvcr.designsystem.kit.foundation.rememberPressProgress
import com.pocketvcr.designsystem.kit.layout.safePadding
import com.pocketvcr.designsystem.kit.text.FittedText
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.ShadowCast
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.ContentsSample
import com.pocketvcr.feature.library.ui.contents.TapeContentsAction
import com.pocketvcr.feature.library.ui.contentsState
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_action_choose_photos
import com.pocketvcr.resources.contents_action_done
import com.pocketvcr.resources.contents_action_earlier_description
import com.pocketvcr.resources.contents_action_find
import com.pocketvcr.resources.contents_action_later_description
import com.pocketvcr.resources.contents_action_ok
import com.pocketvcr.resources.contents_action_picture
import com.pocketvcr.resources.contents_action_retry
import com.pocketvcr.resources.contents_action_take_off
import com.pocketvcr.resources.contents_action_trim
import com.pocketvcr.resources.contents_joined
import com.pocketvcr.resources.contents_note_copy_only
import com.pocketvcr.resources.contents_note_copy_only_outside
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
import com.pocketvcr.resources.contents_order_of
import com.pocketvcr.resources.contents_progress
import com.pocketvcr.resources.contents_row_part
import com.pocketvcr.resources.contents_tag_failed
import com.pocketvcr.resources.contents_tag_stopped
import com.pocketvcr.resources.contents_tag_trimmed
import com.pocketvcr.resources.contents_tag_uncopied
import com.pocketvcr.resources.contents_tag_unfit
import com.pocketvcr.resources.tape_missing
import com.pocketvcr.ui.contents.ContentsEntry
import com.pocketvcr.ui.contents.RowKind
import com.pocketvcr.ui.contents.RowNote
import com.pocketvcr.ui.contents.RowTag
import com.pocketvcr.ui.contents.noteKinds
import com.pocketvcr.ui.contents.strip.word
import com.pocketvcr.ui.contents.tagKind
import com.pocketvcr.ui.copy.clock
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.copy.toTapeDate
import com.pocketvcr.ui.sleeve.MissingPicture
import com.pocketvcr.ui.sleeve.PictureThumb
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

/**
 * Holds the picked video's bar at the foot of a narrow screen: a sheet that reaches under the bottom system bar.
 */
@Composable
internal fun ContentsPickedStrip(
  entry: ContentsEntry,
  index: Int,
  videos: Int,
  numbered: Int,
  picture: ImageBitmap?,
  zone: TimeZone,
  onDone: () -> Unit,
  onPicture: () -> Unit,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  BarSheet(modifier) { ContentsPicked(entry, index, videos, numbered, picture, zone, onDone, onPicture, dispatcher) }
}

/**
 * Draws the sheet at the foot of a narrow screen, which reaches under the bottom system bar.
 */
@Composable
internal fun BarSheet(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  ProvideGround(Ground.Paper) {
    val colors = Theme.colors
    val line = Theme.borders.regular
    Column(
      modifier
        .fillMaxWidth()
        .clip(Theme.shapes.sheet)
        .background(colors.surface)
        .border(line, colors.outline, Theme.shapes.sheet)
        // The sheet runs off the foot of the screen, so its bottom edge is not drawn.
        .drawBehind { drawRect(colors.surface, Offset(line.toPx(), size.height - line.toPx())) }
        .safePadding(WindowInsetsSides.Bottom)
        .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
    ) {
      content()
    }
  }
}

/**
 * Holds the picked video's bar as a card, for the wide screen's pane.
 */
@Composable
internal fun ContentsPickedCard(
  entry: ContentsEntry,
  index: Int,
  videos: Int,
  numbered: Int,
  picture: ImageBitmap?,
  zone: TimeZone,
  onDone: () -> Unit,
  onPicture: () -> Unit,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  BarCard(modifier) { ContentsPicked(entry, index, videos, numbered, picture, zone, onDone, onPicture, dispatcher) }
}

/**
 * Draws the bar as a card, for the wide screen's pane.
 */
@Composable
internal fun BarCard(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  ProvideGround(Ground.Paper) {
    Surface(modifier.fillMaxWidth(), shape = Theme.shapes.md, elevation = Theme.elevation.md) {
      Column(Modifier.padding(Theme.spacing.md)) { content() }
    }
  }
}

/**
 * Says which video is picked and puts its actions under it: Trim, Picture and Take off for one that plays or is being
 * made ready, and the note with its way out for any other. A video that can move is named in a stepper that moves it one
 * place earlier or later. [index] is its place among [videos], which says whether it has anywhere to go.
 */
@Composable
private fun ContentsPicked(
  entry: ContentsEntry,
  index: Int,
  videos: Int,
  numbered: Int,
  picture: ImageBitmap?,
  zone: TimeZone,
  onDone: () -> Unit,
  onPicture: () -> Unit,
  dispatcher: Dispatcher<TapeContentsAction>,
) {
  val colors = Theme.colors
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    if (entry.steps) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OrderStepper(entry, index, videos, numbered, dispatcher, Modifier.weight(1f))
        IconButton(Icons.Check, stringResource(Res.string.contents_action_done), onClick = onDone)
      }
      Row(
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        entry.secondLine(zone)?.let { Text(it, color = colors.contentMuted, style = Theme.typography.label) }
        entry.tagKind?.takeIf { entry.plays }?.let { tag ->
          Tag(text = tag.text(), color = colors.surface, style = Theme.typography.caption)
        }
      }
    } else {
      Row(
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        PictureThumb(
          picture = picture.takeIf { entry.kind != RowKind.Gone },
          colorFilter = MissingPicture,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs / 2)) {
          Text(entry.title(), style = Theme.typography.cardTitle)
          entry.secondLine(zone)?.let { Text(it, color = colors.contentMuted, style = Theme.typography.label) }
        }
        IconButton(Icons.Check, stringResource(Res.string.contents_action_done), onClick = onDone)
      }
    }
    entry.noteKinds(only = videos == 1).forEach { note ->
      Text(note.text(), color = if (note.danger) colors.danger else colors.content, style = Theme.typography.label)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
      Actions(entry, videos, onPicture, dispatcher)
    }
  }
}

// The kinds whose place on the tape can change: the ones Trim is offered for.
private val ContentsEntry.steps: Boolean
  get() = kind == RowKind.Plays || kind == RowKind.Preparing

/**
 * Names the picked video by its place, "Video 2 of 3", between a step earlier and a step later. A side with nowhere
 * to go is dead.
 */
@Composable
private fun OrderStepper(
  entry: ContentsEntry,
  index: Int,
  videos: Int,
  numbered: Int,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  val colors = Theme.colors
  val shape = Theme.shapes.pill
  val line = Theme.borders.regular
  val name =
    if (entry.number != null) {
      stringResource(Res.string.contents_order_of, entry.number, numbered)
    } else {
      entry.title()
    }
  Row(
    modifier =
      modifier
        .height(Theme.sizes.touchTarget)
        .clip(shape)
        .background(colors.surface)
        .border(line, colors.outline, shape),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Step(
      icon = Icons.ArrowLeft,
      description = stringResource(Res.string.contents_action_earlier_description),
      enabled = entry.canMove(videos) && index > 0,
      onClick = { dispatcher(TapeContentsAction.Move(entry.id, index - 1)) },
    )
    Box(Modifier.fillMaxHeight().width(line).background(colors.outline))
    Row(
      modifier = Modifier.weight(1f).padding(horizontal = Theme.spacing.xs),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      entry.color?.let { color ->
        Box(
          Modifier
            .size(Theme.sizes.orderDot)
            .background(color.fill, Theme.shapes.circle)
            .border(Theme.borders.thin, colors.outline, Theme.shapes.circle),
        )
      }
      val style = Theme.typography.button
      FittedText(
        name,
        modifier = Modifier.weight(1f, fill = false).height(with(LocalDensity.current) { style.lineHeight.toDp() }),
        style = style,
        maxLines = 1,
      )
    }
    Box(Modifier.fillMaxHeight().width(line).background(colors.outline))
    Step(
      icon = Icons.ArrowRight,
      description = stringResource(Res.string.contents_action_later_description),
      enabled = entry.canMove(videos) && index < videos - 1,
      onClick = { dispatcher(TapeContentsAction.Move(entry.id, index + 1)) },
    )
  }
}

@Composable
private fun Step(
  icon: ImageVector,
  description: String,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  val colors = Theme.colors
  Box(
    modifier =
      Modifier
        .fillMaxHeight()
        .width(Theme.sizes.touchTarget)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = description },
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, tint = if (enabled) colors.outline else colors.contentMuted, size = Theme.sizes.iconMedium)
  }
}

@Composable
private fun ContentsEntry.title(): String =
  when {
    number != null -> stringResource(Res.string.contents_order_mark, number)
    kind == RowKind.Preparing -> stringResource(Res.string.contents_progress)
    else -> tagKind?.text() ?: stringResource(kind.word)
  }

@Composable
private fun ContentsEntry.secondLine(zone: TimeZone): String? {
  val date = recordedAt?.toTapeDate(zone)?.date()
  val length =
    when {
      !plays -> null
      trimmed -> stringResource(Res.string.contents_row_part, length.clock(), sourceLength.clock())
      else -> length.tapeLength()
    }
  return if (date != null &&
    length != null
  ) {
    stringResource(Res.string.contents_joined, date, length)
  } else {
    date ?: length
  }
}

@Composable
private fun RowScope.Actions(
  entry: ContentsEntry,
  videos: Int,
  onPicture: () -> Unit,
  dispatcher: Dispatcher<TapeContentsAction>,
) {
  val colors = Theme.colors
  val tile = Modifier.weight(1f)
  if (entry.kind == RowKind.Failed) {
    BarAction(
      stringResource(Res.string.contents_action_ok),
      Icons.Check,
      onClick = { dispatcher(TapeContentsAction.Dismiss(entry.id)) },
      modifier = tile,
    )
    return
  }
  if (entry.canRetry) {
    BarAction(
      stringResource(Res.string.contents_action_retry),
      Icons.Rewind,
      onClick = { dispatcher(TapeContentsAction.Retry(entry.id)) },
      modifier = tile,
      fill = colors.highlight,
    )
  } else if (entry.kind != RowKind.Gone) {
    BarAction(
      stringResource(Res.string.contents_action_trim),
      Icons.Trim,
      onClick = { dispatcher(TapeContentsAction.Trim(entry.id)) },
      modifier = tile,
      enabled = entry.canTrim,
      fill = colors.highlight,
    )
    BarAction(
      stringResource(Res.string.contents_action_picture),
      Icons.Picture,
      onClick = onPicture,
      modifier = tile,
      enabled = entry.canTrim,
    )
    if (entry.copyOnly && entry.outside) {
      BarAction(
        stringResource(Res.string.contents_action_choose_photos),
        Icons.Add,
        onClick = { dispatcher(TapeContentsAction.ChoosePhotos) },
        modifier = tile,
      )
    }
  } else if (entry.kind == RowKind.Gone) {
    BarAction(
      stringResource(Res.string.contents_action_find),
      Icons.Video,
      onClick = { dispatcher(TapeContentsAction.FindVideo(entry.id)) },
      modifier = tile,
      fill = colors.highlight,
    )
    if (entry.outside) {
      BarAction(
        stringResource(Res.string.contents_action_choose_photos),
        Icons.Add,
        onClick = { dispatcher(TapeContentsAction.ChoosePhotos) },
        modifier = tile,
      )
    }
  }
  BarAction(
    stringResource(Res.string.contents_action_take_off),
    Icons.Eject,
    onClick = { dispatcher(TapeContentsAction.TakeOff(entry.id)) },
    modifier = tile,
    enabled = videos > 1,
    tone = colors.danger,
  )
}

/**
 * Draws a dead action flat with its word muted, so the reason for it can be read in the bar's note. [description]
 * replaces the word for a screen reader.
 */
@Composable
internal fun BarAction(
  text: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  fill: Color = Theme.colors.surface,
  tone: Color = Theme.colors.outline,
  description: String? = null,
) {
  val colors = Theme.colors
  val shape = Theme.shapes.sm
  val interaction = remember { MutableInteractionSource() }
  val press = rememberPressProgress(interaction)
  val ink = if (enabled) tone else colors.contentMuted
  val raised =
    if (enabled) {
      Modifier.pressIntoShadow(press, Theme.elevation.sm, shape, colors.shadow, ShadowCast.Diagonal)
    } else {
      Modifier
    }
  Column(
    modifier =
      modifier
        .heightIn(min = Theme.sizes.barAction)
        .then(raised)
        .clip(shape)
        .background(if (enabled) fill else colors.surface)
        .border(Theme.borders.regular, ink, shape)
        .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
        .semantics { if (description != null) contentDescription = description }
        .padding(horizontal = Theme.spacing.xxs, vertical = Theme.spacing.xs),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs / 2, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(icon, tint = ink, size = Theme.sizes.iconMedium)
    val style = Theme.typography.buttonSmall
    FittedText(
      text,
      modifier = Modifier.fillMaxWidth().height(with(LocalDensity.current) { style.lineHeight.toDp() }),
      color = ink,
      style = style,
      maxLines = 1,
    )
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
private fun RowNote.text(): String =
  stringResource(
    when (this) {
      RowNote.Failed -> Res.string.contents_note_failed
      RowNote.Uncopied -> Res.string.contents_note_uncopied
      RowNote.Stopped -> Res.string.contents_note_stopped
      RowNote.Outside -> Res.string.contents_note_outside
      RowNote.Gone -> Res.string.contents_note_gone
      RowNote.CopyOnly -> Res.string.contents_note_copy_only
      RowNote.CopyOnlyOutside -> Res.string.contents_note_copy_only_outside
      RowNote.Making -> Res.string.contents_note_making
      RowNote.Waiting -> Res.string.contents_note_waiting
      RowNote.Unfit -> Res.string.contents_note_unfit
      RowNote.Only -> Res.string.contents_note_only
    },
  )

private class PreviewPicked(
  val sample: ContentsSample,
  val index: Int,
)

// A video that plays, a trimmed one, the only one, one being made ready, each kind that does not play, and one that
// plays from its copy.
private class ContentsPickedProvider : PreviewParameterProvider<PreviewPicked> {
  override val values =
    sequenceOf(
      PreviewPicked(ContentsSample.Several, 1),
      PreviewPicked(ContentsSample.Several, 0),
      PreviewPicked(ContentsSample.Trimmed, 2),
      PreviewPicked(ContentsSample.Unfit, 2),
      PreviewPicked(ContentsSample.One, 0),
      PreviewPicked(ContentsSample.Preparing, 3),
      PreviewPicked(ContentsSample.Uncopied, 3),
      PreviewPicked(ContentsSample.Stopped, 3),
      PreviewPicked(ContentsSample.Gone, 1),
      PreviewPicked(ContentsSample.Limited, 1),
      PreviewPicked(ContentsSample.CopyOnly, 1),
      PreviewPicked(ContentsSample.CopyOnlyLimited, 1),
      PreviewPicked(ContentsSample.Failed, 5),
    )
}

@Composable
private fun PreviewBar(picked: PreviewPicked) {
  val state = contentsState(picked.sample)
  val index = picked.index.coerceAtMost(state.rows.lastIndex)
  ContentsPickedStrip(
    entry = state.rows[index],
    index = index,
    videos = state.videos,
    numbered = state.rows.count { it.number != null },
    picture = null,
    zone = TimeZone.UTC,
    onDone = {},
    onPicture = {},
    dispatcher = {},
  )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ContentsPickedPreview(
  @PreviewParameter(ContentsPickedProvider::class) picked: PreviewPicked,
) {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewBar(picked) }
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun ContentsPickedSmallPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewBar(PreviewPicked(ContentsSample.Several, 1)) }
}

@LargeTextPreview
@Composable
private fun ContentsPickedLargeTextPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewBar(PreviewPicked(ContentsSample.Trimmed, 2)) }
}

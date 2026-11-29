package com.pocketvcr.feature.library.ui.grid.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.button.IconButton
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.kit.text.ScreenTitle
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.grid.GridSelection
import com.pocketvcr.feature.library.ui.grid.GridTarget
import com.pocketvcr.feature.library.ui.grid.VideoGridAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.grid_browse
import com.pocketvcr.resources.grid_choose_more
import com.pocketvcr.resources.grid_select
import com.pocketvcr.resources.grid_shared_note
import com.pocketvcr.resources.grid_stop_selecting
import com.pocketvcr.resources.grid_tagline
import com.pocketvcr.resources.grid_tagline_add_to
import com.pocketvcr.resources.grid_tagline_selecting
import com.pocketvcr.resources.grid_title
import com.pocketvcr.resources.grid_title_add_to
import com.pocketvcr.resources.grid_title_selecting
import com.pocketvcr.ui.print.BackButton
import com.pocketvcr.ui.print.ColourBar
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun GridHeader(
  tagline: Boolean,
  inline: Boolean,
  showSelect: Boolean,
  selection: GridSelection,
  dispatcher: Dispatcher<VideoGridAction>,
  modifier: Modifier = Modifier,
) {
  val title =
    when {
      selection.target != null -> Res.string.grid_title_add_to
      selection.selecting -> Res.string.grid_title_selecting
      else -> Res.string.grid_title
    }
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
  ) {
    Row(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (selection.selecting) {
        IconButton(
          icon = Icons.Close,
          contentDescription = stringResource(Res.string.grid_stop_selecting),
          onClick = dispatcher.rememberRelay(VideoGridAction.StopSelecting),
          elevation = Theme.elevation.sm,
        )
      } else {
        BackButton(onClick = dispatcher.rememberRelay(VideoGridAction.Back))
      }
      if (inline) ScreenTitle(title, modifier = Modifier.weight(1f), style = Theme.typography.title, maxLines = 1)
      if (!inline) Spacer(Modifier.weight(1f))
      if (showSelect && !selection.selecting) {
        Button(
          text = Res.string.grid_select,
          onClick = dispatcher.rememberRelay(VideoGridAction.Select),
          variant = ButtonVariant.Outline,
          size = ButtonSize.Small,
          elevation = Theme.elevation.sm,
        )
      }
      Button(
        text = Res.string.grid_browse,
        onClick = dispatcher.rememberRelay(VideoGridAction.Browse),
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
        elevation = Theme.elevation.sm,
      )
    }
    if (!inline) {
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
        ScreenTitle(title)
        // It reads wrongly above "No videos here" and "Photos access is off".
        if (tagline) Text(tagline(selection), style = Theme.typography.body)
      }
    }
    ColourBar()
  }
}

@Composable
private fun tagline(selection: GridSelection): String =
  when {
    selection.target != null -> {
      stringResource(
        Res.string.grid_tagline_add_to,
        selection.target.held,
        selection.target.name,
      )
    }
    selection.selecting -> {
      stringResource(Res.string.grid_tagline_selecting)
    }
    else -> {
      stringResource(Res.string.grid_tagline)
    }
  }

@Composable
internal fun GridSharedRow(
  dispatcher: Dispatcher<VideoGridAction>,
  modifier: Modifier = Modifier,
) {
  // The end and bottom padding leave room for the card's shadow.
  Surface(
    modifier = modifier.fillMaxWidth().padding(end = Theme.elevation.md, bottom = Theme.elevation.md),
    elevation = Theme.elevation.md,
  ) {
    Row(
      modifier =
        Modifier.padding(
          start = Theme.spacing.md,
          top = Theme.spacing.sm,
          end = Theme.spacing.sm,
          bottom = Theme.spacing.sm,
        ),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(Res.string.grid_shared_note, modifier = Modifier.weight(1f), style = Theme.typography.label)
      Button(
        text = Res.string.grid_choose_more,
        onClick = dispatcher.rememberRelay(VideoGridAction.ChooseMore),
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
      )
    }
  }
}

private class PreviewGridHeader(
  val selection: GridSelection = GridSelection.Idle,
  val tagline: Boolean = true,
  val inline: Boolean = false,
  val showSelect: Boolean = true,
)

private class GridHeaderProvider : PreviewParameterProvider<PreviewGridHeader> {
  override val values =
    sequenceOf(
      PreviewGridHeader(),
      PreviewGridHeader(tagline = false, showSelect = false),
      PreviewGridHeader(selection = GridSelection(selecting = true)),
      PreviewGridHeader(selection = GridSelection(selecting = true, target = GridTarget("Lake weekend", held = 4))),
      PreviewGridHeader(inline = true),
    )
}

@WindowPreviews
@Composable
private fun GridHeaderPreview(
  @PreviewParameter(GridHeaderProvider::class) header: PreviewGridHeader,
) {
  PreviewTheme {
    Column {
      GridHeader(header.tagline, header.inline, header.showSelect, header.selection, dispatcher = {})
      GridSharedRow(dispatcher = {})
    }
  }
}

@LargeTextPreview
@Composable
private fun GridHeaderLargeTextPreview() {
  PreviewTheme {
    Column {
      GridHeader(tagline = true, inline = false, showSelect = true, selection = GridSelection.Idle, dispatcher = {})
      GridSharedRow(dispatcher = {})
    }
  }
}

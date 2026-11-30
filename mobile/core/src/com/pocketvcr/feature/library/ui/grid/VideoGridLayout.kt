package com.pocketvcr.feature.library.ui.grid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.feedback.EmptyState
import com.pocketvcr.designsystem.kit.feedback.Spinner
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.layout.bottomBarInset
import com.pocketvcr.designsystem.kit.layout.safePadding
import com.pocketvcr.designsystem.kit.layout.topBarInset
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.grid.components.BarLayout
import com.pocketvcr.feature.library.ui.grid.components.GridHeader
import com.pocketvcr.feature.library.ui.grid.components.GridSharedRow
import com.pocketvcr.feature.library.ui.grid.components.OverLimitDialog
import com.pocketvcr.feature.library.ui.grid.components.SelectionBar
import com.pocketvcr.feature.library.ui.grid.components.SelectionBarState
import com.pocketvcr.feature.library.ui.grid.components.VideoGrid
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.grid_browse
import com.pocketvcr.resources.grid_empty_body
import com.pocketvcr.resources.grid_empty_title
import com.pocketvcr.resources.grid_failed
import com.pocketvcr.resources.grid_failed_retry
import com.pocketvcr.resources.grid_loading
import com.pocketvcr.resources.grid_open_settings
import com.pocketvcr.resources.grid_opening
import com.pocketvcr.resources.grid_refused_body
import com.pocketvcr.resources.grid_refused_title
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun VideoGridScreen(
  state: VideoGridModel.State,
  readers: GridReaders,
  zone: TimeZone,
  dispatcher: Dispatcher<VideoGridAction>,
  modifier: Modifier = Modifier,
) {
  val content = state.content
  val sharedRow = state.showsSharedRow
  val opening = state.opening
  val selection = state.selection(state.targetName(zone))
  GroundSurface(Ground.Aisle, modifier = modifier.fillMaxSize()) {
    BoxWithConstraints(Modifier.fillMaxSize().safePadding(WindowInsetsSides.Horizontal)) {
      val wide = maxWidth > maxHeight
      val barLayout =
        when {
          !wide -> BarLayout.Strip
          maxHeight >= Theme.sizes.selectionBarRowHeight -> BarLayout.Float
          else -> BarLayout.Row
        }
      var barHeight by remember { mutableStateOf(0.dp) }
      val density = LocalDensity.current
      if (content == VideoGridContent.Videos) {
        // The header is the grid's first item, so it scrolls away with the videos.
        // The grid runs under both bars and pads its own head and foot.
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          VideoGrid(
            sections = state.sections,
            sharedRow = sharedRow,
            inlineHeader = wide,
            onShelf = state.onShelf,
            opening = opening,
            nextSleeve = state.nextSleeve,
            selection = selection,
            top = topBarInset(),
            bottom = if (selection.bar != null && barLayout != BarLayout.Float) barHeight else bottomBarInset(),
            thumbnail = readers.thumbnail,
            inCloud = readers.inCloud,
            zone = zone,
            dispatcher = dispatcher,
          )
          if (state.adding && opening == null) {
            Spinner(contentDescription = stringResource(Res.string.grid_opening))
          }
        }
      } else {
        // Nothing here scrolls, so the header stays above it and the rest keeps clear of the bottom bar.
        Column(Modifier.fillMaxSize().safePadding(WindowInsetsSides.Top)) {
          GridHeader(
            tagline = false,
            inline = wide,
            showSelect = false,
            selection = selection,
            dispatcher = dispatcher,
            modifier = Modifier.padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
          )
          if (sharedRow) {
            GridSharedRow(
              dispatcher = dispatcher,
              modifier =
                Modifier.padding(
                  start = Theme.spacing.screenSide,
                  top = Theme.spacing.xs,
                  end = Theme.spacing.screenSide,
                  bottom = Theme.spacing.xs,
                ),
            )
          }
          Box(
            Modifier.weight(1f).fillMaxWidth().safePadding(WindowInsetsSides.Bottom),
            contentAlignment = Alignment.Center,
          ) {
            when (content) {
              VideoGridContent.Videos, VideoGridContent.Blank -> {}
              VideoGridContent.Spinner -> {
                Spinner(contentDescription = stringResource(Res.string.grid_loading))
              }
              VideoGridContent.Empty -> {
                EmptyGrid(dispatcher)
              }
              VideoGridContent.Refused -> {
                RefusedGrid(dispatcher)
              }
              VideoGridContent.Failed -> {
                FailedGrid(dispatcher)
              }
            }
          }
        }
      }
      selection.bar?.let { bar ->
        SelectionBar(
          state = bar,
          layout = barLayout,
          onAction = dispatcher.rememberRelay(VideoGridAction.Confirm),
          modifier =
            Modifier
              .align(if (barLayout == BarLayout.Float) Alignment.BottomEnd else Alignment.BottomCenter)
              .then(if (barLayout == BarLayout.Float) Modifier.padding(Theme.spacing.xxl) else Modifier)
              .onSizeChanged { barHeight = with(density) { it.height.toDp() } },
        )
      }
      OverLimitDialog(
        over = state.overLimit,
        zone = zone,
        reader = readers.leftOff,
        onDismiss = dispatcher.rememberRelay(VideoGridAction.DismissOverLimit),
      )
    }
  }
}

@Composable
private fun EmptyGrid(dispatcher: Dispatcher<VideoGridAction>) {
  EmptyState(
    title = stringResource(Res.string.grid_empty_title),
    body = stringResource(Res.string.grid_empty_body),
    action = {
      Button(text = Res.string.grid_browse, onClick = dispatcher.rememberRelay(VideoGridAction.Browse))
    },
  )
}

@Composable
private fun RefusedGrid(dispatcher: Dispatcher<VideoGridAction>) {
  EmptyState(
    title = stringResource(Res.string.grid_refused_title),
    body = stringResource(Res.string.grid_refused_body),
    action = {
      Column(
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Button(text = Res.string.grid_open_settings, onClick = dispatcher.rememberRelay(VideoGridAction.OpenSettings))
        Button(
          text = Res.string.grid_browse,
          onClick = dispatcher.rememberRelay(VideoGridAction.Browse),
          variant = ButtonVariant.Outline,
          elevation = Theme.elevation.sm,
        )
      }
    },
  )
}

@Composable
private fun FailedGrid(dispatcher: Dispatcher<VideoGridAction>) {
  EmptyState(
    title = stringResource(Res.string.grid_failed),
    action = {
      Button(text = Res.string.grid_failed_retry, onClick = dispatcher.rememberRelay(VideoGridAction.Retry))
    },
  )
}

private fun VideoGridModel.State.selection(targetName: String?): GridSelection =
  if (!selecting) {
    GridSelection.Idle
  } else {
    GridSelection(
      selecting = true,
      picked = picked,
      onTape = onTape,
      drained = limits.room <= 0,
      bar = SelectionBarState.of(limits, note, inCloud.size, action),
      target = target?.let { GridTarget(targetName.orEmpty(), it.tape.parts.size) },
    )
  }

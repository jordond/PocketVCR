package com.pocketvcr.feature.library.ui.grid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.core.domain.library.DeviceVideo
import com.pocketvcr.core.domain.library.DeviceVideoId
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.runtime
import com.pocketvcr.core.platform.files.rememberVideoLibraryPermission
import com.pocketvcr.core.platform.files.rememberVideoPicker
import com.pocketvcr.feature.library.ui.grid.components.BarLayout
import com.pocketvcr.feature.library.ui.grid.components.CellSelection
import com.pocketvcr.feature.library.ui.grid.components.LeftOffRows
import com.pocketvcr.feature.library.ui.grid.components.MonthHeading
import com.pocketvcr.feature.library.ui.grid.components.OverLimitDialog
import com.pocketvcr.feature.library.ui.grid.components.SelectionBar
import com.pocketvcr.feature.library.ui.grid.components.SelectionBarState
import com.pocketvcr.feature.library.ui.grid.components.VideoCell
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.grid_browse
import com.pocketvcr.resources.grid_choose_more
import com.pocketvcr.resources.grid_empty_body
import com.pocketvcr.resources.grid_empty_title
import com.pocketvcr.resources.grid_failed
import com.pocketvcr.resources.grid_failed_retry
import com.pocketvcr.resources.grid_loading
import com.pocketvcr.resources.grid_open_settings
import com.pocketvcr.resources.grid_opening
import com.pocketvcr.resources.grid_refused_body
import com.pocketvcr.resources.grid_refused_title
import com.pocketvcr.resources.grid_select
import com.pocketvcr.resources.grid_shared_note
import com.pocketvcr.resources.grid_stop_selecting
import com.pocketvcr.resources.grid_tagline
import com.pocketvcr.resources.grid_tagline_add_to
import com.pocketvcr.resources.grid_tagline_selecting
import com.pocketvcr.resources.grid_title
import com.pocketvcr.resources.grid_title_add_to
import com.pocketvcr.resources.grid_title_selecting
import com.pocketvcr.resources.shelf_unreadable
import com.pocketvcr.resources.taping_all_failed
import com.pocketvcr.ui.components.ColourBar
import com.pocketvcr.ui.components.SleevePrint
import com.pocketvcr.ui.components.adaptiveColumns
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.moment
import com.pocketvcr.ui.components.tapeLength
import com.pocketvcr.ui.components.taping.FlightCell
import com.pocketvcr.ui.components.toTapeDate
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.EmptyState
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.Spinner
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.bottomBarInset
import com.pocketvcr.ui.kit.safePadding
import com.pocketvcr.ui.kit.snackbar.SnackbarHostState
import com.pocketvcr.ui.kit.snackbar.SnackbarMessage
import com.pocketvcr.ui.kit.snackbar.SnackbarProvider
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.locals.LocalGate
import com.pocketvcr.ui.navigation.SeveralActions
import com.pocketvcr.ui.navigation.SeveralRun
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** The video grid: the device's videos newest first, under a heading for each month. */
@Composable
internal fun VideoGridScreen(
  content: VideoGridContent,
  sharedRow: Boolean,
  sections: List<GridSection>,
  onShelf: Map<DeviceVideoId, TapeId>,
  opening: DeviceVideoId?,
  adding: Boolean,
  nextSleeve: Sleeve,
  selection: GridSelection,
  overLimit: OverLimit?,
  thumbnail: suspend (DeviceVideoId, Int) -> ImageBitmap?,
  leftOff: LeftOffRows,
  inCloud: suspend (VideoRef) -> Boolean,
  zone: TimeZone,
  dispatcher: Dispatcher<VideoGridAction>,
  modifier: Modifier = Modifier,
) {
  Ground(Ground.Aisle, modifier = modifier.fillMaxSize()) {
    BoxWithConstraints(Modifier.fillMaxSize().safePadding(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)) {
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
        // The grid runs under the bottom bar and pads its own foot.
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          VideoGrid(
            sections = sections,
            sharedRow = sharedRow,
            inlineHeader = wide,
            onShelf = onShelf,
            opening = opening,
            nextSleeve = nextSleeve,
            selection = selection,
            bottom = if (selection.bar != null && barLayout != BarLayout.Float) barHeight else bottomBarInset(),
            thumbnail = thumbnail,
            inCloud = inCloud,
            zone = zone,
            dispatcher = dispatcher,
          )
          if (adding && opening == null) {
            Spinner(contentDescription = stringResource(Res.string.grid_opening))
          }
        }
      } else {
        // Nothing here scrolls, so the header stays above it and the rest keeps clear of the bottom bar.
        Column(Modifier.fillMaxSize()) {
          Header(
            tagline = false,
            inline = wide,
            showSelect = false,
            selection = selection,
            dispatcher = dispatcher,
            modifier = Modifier.padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
          )
          if (sharedRow) {
            SharedRow(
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
        over = overLimit,
        zone = zone,
        reader = leftOff,
        onDismiss = dispatcher.rememberRelay(VideoGridAction.DismissOverLimit),
      )
    }
  }
}

@Composable
private fun Header(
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
        IconButton(
          icon = Icons.Back,
          contentDescription = stringResource(Res.string.action_back),
          onClick = dispatcher.rememberRelay(VideoGridAction.Back),
          elevation = Theme.elevation.sm,
        )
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
private fun SharedRow(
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

@Composable
private fun VideoGrid(
  sections: List<GridSection>,
  sharedRow: Boolean,
  inlineHeader: Boolean,
  onShelf: Map<DeviceVideoId, TapeId>,
  opening: DeviceVideoId?,
  nextSleeve: Sleeve,
  selection: GridSelection,
  bottom: Dp,
  thumbnail: suspend (DeviceVideoId, Int) -> ImageBitmap?,
  inCloud: suspend (VideoRef) -> Boolean,
  zone: TimeZone,
  dispatcher: Dispatcher<VideoGridAction>,
) {
  val state = rememberLazyGridState()
  val side = Theme.spacing.screenSide
  val gap = Theme.spacing.md
  val density = LocalDensity.current

  LaunchedEffect(state, sections) {
    snapshotFlow {
      val info = state.layoutInfo
      (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - NearEndItems
    }.collect { near -> if (near) dispatcher(VideoGridAction.NearEnd) }
  }

  // The header and the shared row are the grid's first items, ahead of the sections.
  val lead = if (sharedRow) 2 else 1
  val stuck by remember(sections, lead) {
    derivedStateOf { sections.sectionAt(state.firstVisibleItemIndex - lead)?.takeIf { it.month != null } }
  }

  BoxWithConstraints(Modifier.fillMaxSize()) {
    val columns = videoColumns(maxWidth, side, gap)
    val thumbnailPx = with(density) { ((maxWidth - side * 2 - gap * (columns - 1)) / columns).roundToPx() }
    LazyVerticalGrid(
      columns = GridCells.Fixed(columns),
      state = state,
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = side, end = side, bottom = Theme.spacing.xl + bottom),
      verticalArrangement = Arrangement.spacedBy(gap),
      horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
      item(key = HeaderKey, span = { GridItemSpan(maxLineSpan) }, contentType = HeaderType) {
        Header(
          tagline = true,
          inline = inlineHeader,
          showSelect = true,
          selection = selection,
          dispatcher = dispatcher,
          modifier = Modifier.padding(top = Theme.spacing.md),
        )
      }
      if (sharedRow) {
        item(key = SharedRowKey, span = { GridItemSpan(maxLineSpan) }, contentType = SharedRowType) {
          SharedRow(dispatcher)
        }
      }
      sections.forEachIndexed { index, section ->
        val month = section.month
        if (month != null) {
          item(key = section.key, span = { GridItemSpan(maxLineSpan) }, contentType = HeadingType) {
            MonthHeading(month.month, month.year, section.videos.size, bandColor(index))
          }
        }
        items(section.videos, key = { it.id.value }, contentType = { CellType }) { video ->
          VideoCell(
            video = video,
            onShelf = video.id in onShelf,
            away = video.id == opening,
            sleeveColor = nextSleeve.color,
            zone = zone,
            thumbnailPx = thumbnailPx,
            thumbnail = thumbnail,
            inCloud = inCloud,
            selection = selection.cellOf(video.id),
            onClick = {
              dispatcher(
                if (selection.selecting) VideoGridAction.Pick(video.id) else VideoGridAction.Open(video.id, it),
              )
            },
          )
        }
      }
    }
    // The grid has no sticky header of its own, so the month of the first row on screen is drawn over its top edge.
    stuck?.let { section ->
      val month = section.month ?: return@let
      MonthHeading(
        month = month.month,
        year = month.year,
        count = section.videos.size,
        color = bandColor(sections.indexOf(section)),
        modifier = Modifier.padding(horizontal = side).clearAndSetSemantics { },
      )
    }
  }
}

private fun GridSelection.cellOf(id: DeviceVideoId): CellSelection {
  val place = picked.indexOf(id)
  return when {
    !selecting -> CellSelection.Off
    place >= 0 -> CellSelection.Picked(place + 1, picked.size)
    id in onTape -> CellSelection.OnTape
    drained -> CellSelection.Drained
    else -> CellSelection.Pickable
  }
}

/** As many columns as fit with no cell narrower than the theme's smallest, and never fewer than three. */
@Composable
private fun videoColumns(
  width: Dp,
  side: Dp,
  gap: Dp,
): Int = adaptiveColumns(width.value, side.value, gap.value, Theme.sizes.gridCellMin.value, FewestColumns)

/** The band of the section at [index], in rotation so that no two neighbours match. */
private fun bandColor(index: Int): SleeveColor = SleeveColor.entries[index.coerceAtLeast(0) % SleeveColor.entries.size]

/** The section of the item at [index], counted from the first section's first item. */
private fun List<GridSection>.sectionAt(index: Int): GridSection? {
  if (index < 0) return null
  var first = 0
  return firstOrNull { section ->
    val size = section.videos.size + if (section.month != null) 1 else 0
    (index < first + size).also { if (!it) first += size }
  }
}

private const val FewestColumns = 3
private const val NearEndItems = 30
private const val HeaderKey = "grid-header"
private const val SharedRowKey = "grid-shared-row"
private const val HeaderType = "header"
private const val SharedRowType = "shared-row"
private const val HeadingType = "heading"
private const val CellType = "cell"

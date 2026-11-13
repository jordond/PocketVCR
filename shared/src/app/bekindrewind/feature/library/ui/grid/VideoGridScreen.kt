package app.bekindrewind.feature.library.ui.grid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.bekindrewind.core.domain.library.DeviceVideo
import app.bekindrewind.core.domain.library.DeviceVideoId
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.rememberVideoLibraryPermission
import app.bekindrewind.core.platform.files.rememberVideoPicker
import app.bekindrewind.feature.library.ui.grid.components.MonthHeading
import app.bekindrewind.feature.library.ui.grid.components.VideoCell
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_back
import app.bekindrewind.resources.grid_browse
import app.bekindrewind.resources.grid_choose_more
import app.bekindrewind.resources.grid_empty_body
import app.bekindrewind.resources.grid_empty_title
import app.bekindrewind.resources.grid_failed
import app.bekindrewind.resources.grid_failed_retry
import app.bekindrewind.resources.grid_loading
import app.bekindrewind.resources.grid_open_settings
import app.bekindrewind.resources.grid_opening
import app.bekindrewind.resources.grid_refused_body
import app.bekindrewind.resources.grid_refused_title
import app.bekindrewind.resources.grid_shared_note
import app.bekindrewind.resources.grid_title
import app.bekindrewind.resources.shelf_unreadable
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonSize
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.EmptyState
import app.bekindrewind.ui.kit.Ground
import app.bekindrewind.ui.kit.IconButton
import app.bekindrewind.ui.kit.Spinner
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.kit.snackbar.SnackbarHostState
import app.bekindrewind.ui.kit.snackbar.SnackbarMessage
import app.bekindrewind.ui.kit.snackbar.SnackbarProvider
import app.bekindrewind.ui.locals.LocalAppNavigator
import app.bekindrewind.ui.theme.Ground
import app.bekindrewind.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun VideoGridScreen(model: VideoGridModel = metroViewModel()) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()
  val picker = rememberVideoPicker(model::add)
  val permission = rememberVideoLibraryPermission(model::resume)
  val snackbars = remember { SnackbarHostState() }
  val zone = remember { TimeZone.currentSystemDefault() }
  val unreadable = stringResource(Res.string.shelf_unreadable)

  LifecycleResumeEffect(model) {
    model.resume()
    onPauseOrDispose { model.leave() }
  }

  HandleEvents(model) { event ->
    when (event) {
      is VideoGridModel.Event.Play -> navigator.toPlayer(event.tape, event.entry)
      VideoGridModel.Event.Unreadable -> snackbars.show(SnackbarMessage(text = unreadable))
    }
  }

  val dispatcher =
    rememberDispatcher<VideoGridAction> { action ->
      when (action) {
        VideoGridAction.Back -> navigator.back()
        VideoGridAction.Browse -> picker.pick()
        VideoGridAction.ChooseMore -> permission.chooseMore()
        VideoGridAction.OpenSettings -> permission.openSettings()
        is VideoGridAction.Open -> model.open(action.id)
        VideoGridAction.NearEnd -> model.nearEnd()
        VideoGridAction.Retry -> model.retry()
      }
    }

  SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
    VideoGridScreen(
      content = state.content,
      sharedRow = state.showsSharedRow,
      videos = state.videos,
      onShelf = state.onShelf,
      opening = state.opening,
      adding = state.adding,
      thumbnail = model.thumbnail,
      inCloud = model.inCloud,
      zone = zone,
      dispatcher = dispatcher,
    )
  }
}

/** The video grid: the device's videos newest first, under a heading for each month. */
@Composable
internal fun VideoGridScreen(
  content: VideoGridContent,
  sharedRow: Boolean,
  videos: List<DeviceVideo>,
  onShelf: Map<DeviceVideoId, TapeId>,
  opening: DeviceVideoId?,
  adding: Boolean,
  thumbnail: suspend (DeviceVideoId, Int) -> ImageBitmap?,
  inCloud: suspend (VideoRef) -> Boolean,
  zone: TimeZone,
  dispatcher: Dispatcher<VideoGridAction>,
  modifier: Modifier = Modifier,
) {
  Ground(Ground.Paper, modifier = modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
      Header(dispatcher)
      if (sharedRow) SharedRow(dispatcher)
      Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        when (content) {
          VideoGridContent.Blank -> {
            Unit
          }
          VideoGridContent.Spinner -> {
            Spinner(contentDescription = stringResource(Res.string.grid_loading))
          }
          VideoGridContent.Videos -> {
            VideoGrid(videos, onShelf, opening, thumbnail, inCloud, zone, dispatcher)
            if (adding && opening == null) {
              Spinner(contentDescription = stringResource(Res.string.grid_opening))
            }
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
}

@Composable
private fun Header(dispatcher: Dispatcher<VideoGridAction>) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(
      icon = Icons.Back,
      contentDescription = stringResource(Res.string.action_back),
      onClick = dispatcher.rememberRelay(VideoGridAction.Back),
    )
    Text(Res.string.grid_title, modifier = Modifier.weight(1f), style = Theme.typography.title)
    Button(
      text = Res.string.grid_browse,
      onClick = dispatcher.rememberRelay(VideoGridAction.Browse),
      variant = ButtonVariant.Outline,
      size = ButtonSize.Small,
    )
  }
}

@Composable
private fun SharedRow(dispatcher: Dispatcher<VideoGridAction>) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      Res.string.grid_shared_note,
      modifier = Modifier.weight(1f),
      color = Theme.colors.contentMuted,
      style = Theme.typography.caption,
    )
    Button(
      text = Res.string.grid_choose_more,
      onClick = dispatcher.rememberRelay(VideoGridAction.ChooseMore),
      variant = ButtonVariant.Outline,
      size = ButtonSize.Small,
    )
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
  videos: List<DeviceVideo>,
  onShelf: Map<DeviceVideoId, TapeId>,
  opening: DeviceVideoId?,
  thumbnail: suspend (DeviceVideoId, Int) -> ImageBitmap?,
  inCloud: suspend (VideoRef) -> Boolean,
  zone: TimeZone,
  dispatcher: Dispatcher<VideoGridAction>,
) {
  val sections = remember(videos, zone) { gridSections(videos, zone) }
  val state = rememberLazyGridState()
  val side = Theme.spacing.screenSide
  val gap = Theme.spacing.xxs
  val density = LocalDensity.current

  LaunchedEffect(state, videos.size) {
    snapshotFlow {
      val info = state.layoutInfo
      (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - NearEndItems
    }.collect { near -> if (near) dispatcher(VideoGridAction.NearEnd) }
  }

  val stuck by remember(sections) {
    derivedStateOf { sections.sectionAt(state.firstVisibleItemIndex)?.month }
  }

  BoxWithConstraints(Modifier.fillMaxSize()) {
    val columns = videoColumns(maxWidth)
    val thumbnailPx = with(density) { ((maxWidth - side * 2 - gap * (columns - 1)) / columns).roundToPx() }
    LazyVerticalGrid(
      columns = GridCells.Fixed(columns),
      state = state,
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = side, end = side, bottom = Theme.spacing.xl),
      verticalArrangement = Arrangement.spacedBy(gap),
      horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
      sections.forEach { section ->
        val month = section.month
        if (month != null) {
          item(key = section.key, span = { GridItemSpan(maxLineSpan) }, contentType = HeadingType) {
            MonthHeading(month.month, month.year)
          }
        }
        items(section.videos, key = { it.id.value }, contentType = { CellType }) { video ->
          VideoCell(
            video = video,
            onShelf = video.id in onShelf,
            opening = video.id == opening,
            zone = zone,
            thumbnailPx = thumbnailPx,
            thumbnail = thumbnail,
            inCloud = inCloud,
            onClick = { dispatcher(VideoGridAction.Open(video.id)) },
          )
        }
      }
    }
    // The grid has no sticky header of its own, so the month of the first row on screen is drawn over its top edge.
    stuck?.let { month ->
      MonthHeading(month.month, month.year, Modifier.padding(horizontal = side).clearAndSetSemantics { })
    }
  }
}

@Composable
private fun videoColumns(width: Dp): Int =
  when {
    width >= Theme.sizes.gridSixColumns -> WideColumns
    width >= Theme.sizes.gridFourColumns -> MediumColumns
    else -> NarrowColumns
  }

private fun List<GridSection>.sectionAt(index: Int): GridSection? {
  var first = 0
  return firstOrNull { section ->
    val size = section.videos.size + if (section.month != null) 1 else 0
    (index < first + size).also { if (!it) first += size }
  }
}

private const val NarrowColumns = 3
private const val MediumColumns = 4
private const val WideColumns = 6
private const val NearEndItems = 30
private const val HeadingType = "heading"
private const val CellType = "cell"

package com.pocketvcr.feature.library.ui.grid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pocketvcr.core.domain.library.DeviceVideo
import com.pocketvcr.core.domain.library.DeviceVideoId
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.rememberVideoLibraryPermission
import com.pocketvcr.core.platform.files.rememberVideoPicker
import com.pocketvcr.feature.library.ui.grid.components.MonthHeading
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
import com.pocketvcr.resources.grid_shared_note
import com.pocketvcr.resources.grid_tagline
import com.pocketvcr.resources.grid_title
import com.pocketvcr.resources.shelf_unreadable
import com.pocketvcr.ui.components.adaptiveColumns
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.EmptyState
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.Spinner
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.snackbar.SnackbarHostState
import com.pocketvcr.ui.kit.snackbar.SnackbarMessage
import com.pocketvcr.ui.kit.snackbar.SnackbarProvider
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.locals.LocalGate
import com.pocketvcr.ui.theme.Ground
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
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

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

  val openGate = LocalGate.current
  HandleEvents(model) { event ->
    when (event) {
      is VideoGridModel.Event.Play -> {
        navigator.taping.clear()
        navigator.toPlayer(event.tape, event.entry)
      }
      is VideoGridModel.Event.Taped -> {
        navigator.shelveNewTape(event.tape)
      }
      VideoGridModel.Event.Unreadable -> {
        navigator.taping.rewind()
        snackbars.show(SnackbarMessage(text = unreadable))
      }
      is VideoGridModel.Event.OpenGate -> {
        navigator.taping.rewind()
        openGate(event.gate)
      }
    }
  }

  val dispatcher =
    rememberDispatcher<VideoGridAction> { action ->
      when (action) {
        VideoGridAction.Back -> {
          navigator.back()
        }
        VideoGridAction.Browse -> {
          picker.pick()
        }
        VideoGridAction.ChooseMore -> {
          permission.chooseMore()
        }
        VideoGridAction.OpenSettings -> {
          permission.openSettings()
        }
        is VideoGridAction.Open -> {
          if (model.open(action.id)) action.origin?.let { navigator.taping.begin(it.print, it.bounds) }
        }
        VideoGridAction.NearEnd -> {
          model.nearEnd()
        }
        VideoGridAction.Retry -> {
          model.retry()
        }
      }
    }

  SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
    VideoGridScreen(
      content = state.content,
      sharedRow = state.showsSharedRow,
      sections = state.sections,
      onShelf = state.onShelf,
      opening = state.opening,
      adding = state.adding,
      nextSleeve = state.nextSleeve,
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
  sections: List<GridSection>,
  onShelf: Map<DeviceVideoId, TapeId>,
  opening: DeviceVideoId?,
  adding: Boolean,
  nextSleeve: Sleeve,
  thumbnail: suspend (DeviceVideoId, Int) -> ImageBitmap?,
  inCloud: suspend (VideoRef) -> Boolean,
  zone: TimeZone,
  dispatcher: Dispatcher<VideoGridAction>,
  modifier: Modifier = Modifier,
) {
  Ground(Ground.Paper, modifier = modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
      Header(tagline = content == VideoGridContent.Videos, dispatcher = dispatcher)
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
            VideoGrid(sections, onShelf, opening, nextSleeve, thumbnail, inCloud, zone, dispatcher)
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
private fun Header(
  tagline: Boolean,
  dispatcher: Dispatcher<VideoGridAction>,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
  ) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      IconButton(
        icon = Icons.Back,
        contentDescription = stringResource(Res.string.action_back),
        onClick = dispatcher.rememberRelay(VideoGridAction.Back),
      )
      Spacer(Modifier.weight(1f))
      Button(
        text = Res.string.grid_browse,
        onClick = dispatcher.rememberRelay(VideoGridAction.Browse),
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
      )
    }
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
      Text(Res.string.grid_title, style = Theme.typography.screenTitle)
      // It reads wrongly above "No videos here" and "Photos access is off".
      if (tagline) {
        Text(Res.string.grid_tagline, color = Theme.colors.contentMuted, style = Theme.typography.body)
      }
    }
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
  sections: List<GridSection>,
  onShelf: Map<DeviceVideoId, TapeId>,
  opening: DeviceVideoId?,
  nextSleeve: Sleeve,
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

  val stuck by remember(sections) {
    derivedStateOf { sections.sectionAt(state.firstVisibleItemIndex)?.month }
  }

  BoxWithConstraints(Modifier.fillMaxSize()) {
    val columns = videoColumns(maxWidth, side, gap)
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
            away = video.id == opening,
            sleeveColor = nextSleeve.color,
            zone = zone,
            thumbnailPx = thumbnailPx,
            thumbnail = thumbnail,
            inCloud = inCloud,
            onClick = { dispatcher(VideoGridAction.Open(video.id, it)) },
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

/** As many columns as fit with no cell narrower than the theme's smallest, and never fewer than three. */
@Composable
private fun videoColumns(
  width: Dp,
  side: Dp,
  gap: Dp,
): Int = adaptiveColumns(width.value, side.value, gap.value, Theme.sizes.gridCellMin.value, FewestColumns)

private fun List<GridSection>.sectionAt(index: Int): GridSection? {
  var first = 0
  return firstOrNull { section ->
    val size = section.videos.size + if (section.month != null) 1 else 0
    (index < first + size).also { if (!it) first += size }
  }
}

private const val FewestColumns = 3
private const val NearEndItems = 30
private const val HeadingType = "heading"
private const val CellType = "cell"

private class PreviewGrid(
  val content: VideoGridContent,
  val sharedRow: Boolean = false,
  val videos: List<DeviceVideo> = emptyList(),
  val onShelf: Set<Int> = emptySet(),
  val opening: Int? = null,
  val adding: Boolean = false,
)

private fun previewVideos(count: Int): List<DeviceVideo> {
  val newest = Instant.parse("2026-11-13T16:05:00Z")
  return List(count) { index ->
    DeviceVideo(
      id = DeviceVideoId("video-$index"),
      video = VideoRef.Uri("content://video/$index"),
      duration = 45.seconds * (index + 1),
      recordedAt = newest - 9.days * index,
    )
  }
}

private class VideoGridProvider : PreviewParameterProvider<PreviewGrid> {
  override val values =
    sequenceOf(
      PreviewGrid(VideoGridContent.Videos, videos = previewVideos(20), onShelf = setOf(1, 4)),
      PreviewGrid(VideoGridContent.Videos, sharedRow = true, videos = previewVideos(5), opening = 2, adding = true),
      PreviewGrid(VideoGridContent.Videos, videos = previewVideos(5), adding = true),
      PreviewGrid(VideoGridContent.Spinner),
      PreviewGrid(VideoGridContent.Empty, sharedRow = true),
      PreviewGrid(VideoGridContent.Refused),
      PreviewGrid(VideoGridContent.Failed),
    )
}

@Preview
@Composable
private fun VideoGridScreenPreview(
  @PreviewParameter(VideoGridProvider::class) grid: PreviewGrid,
) {
  Theme {
    VideoGridScreen(
      content = grid.content,
      sharedRow = grid.sharedRow,
      sections = gridSections(grid.videos, TimeZone.UTC),
      onShelf = grid.onShelf.associate { grid.videos[it].id to TapeId("tape-$it") },
      opening = grid.opening?.let { grid.videos[it].id },
      adding = grid.adding,
      nextSleeve = Sleeve.Magenta,
      thumbnail = { _, _ -> null },
      inCloud = { false },
      zone = TimeZone.UTC,
      dispatcher = {},
    )
  }
}

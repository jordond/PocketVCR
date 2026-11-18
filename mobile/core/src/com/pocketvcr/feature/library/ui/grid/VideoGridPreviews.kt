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
import com.pocketvcr.core.domain.tape.LeftOffFacts
import com.pocketvcr.core.domain.tape.LeftOffReader
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.runtime
import com.pocketvcr.core.platform.files.rememberVideoLibraryPermission
import com.pocketvcr.core.platform.files.rememberVideoPicker
import com.pocketvcr.feature.library.ui.grid.components.BarLayout
import com.pocketvcr.feature.library.ui.grid.components.CellSelection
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
import com.pocketvcr.ui.kit.Spinner
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Text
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
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private class PreviewGrid(
  val content: VideoGridContent,
  val sharedRow: Boolean = false,
  val videos: List<DeviceVideo> = emptyList(),
  val onShelf: Set<Int> = emptySet(),
  val opening: Int? = null,
  val adding: Boolean = false,
  val selection: GridSelection = GridSelection.Idle,
  val overLimit: OverLimit? = null,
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

private fun previewSelection(
  picked: List<Int>,
  limits: PickLimits,
  note: PickNote,
  target: GridTarget? = null,
  onTape: Set<Int> = emptySet(),
  cloud: Int = 0,
): GridSelection {
  val action =
    when {
      picked.isEmpty() -> PickAction.None
      target != null -> PickAction.Add(picked.size)
      else -> PickAction.Put(picked.size)
    }
  return GridSelection(
    selecting = true,
    picked = picked.map { DeviceVideoId("video-$it") },
    onTape = onTape.map { DeviceVideoId("video-$it") }.toSet(),
    drained = limits.room <= 0,
    bar = SelectionBarState.of(limits, note, cloud, action),
    target = target,
  )
}

private val PreviewOver =
  OverLimit(
    bound = PickBound.Tape,
    limit = 12,
    fit = 12,
    leftOff = List(2) { VideoRef.Uri("content://left/$it") },
    proceed = Proceed.Nothing,
  )

private class VideoGridProvider : PreviewParameterProvider<PreviewGrid> {
  private val some = listOf(1, 4, 0)

  override val values =
    sequenceOf(
      PreviewGrid(VideoGridContent.Videos, videos = previewVideos(20), onShelf = setOf(1, 4)),
      PreviewGrid(VideoGridContent.Videos, sharedRow = true, videos = previewVideos(5), opening = 2, adding = true),
      PreviewGrid(VideoGridContent.Videos, videos = previewVideos(5), adding = true),
      PreviewGrid(VideoGridContent.Spinner),
      PreviewGrid(VideoGridContent.Empty, sharedRow = true),
      PreviewGrid(VideoGridContent.Refused),
      PreviewGrid(VideoGridContent.Failed),
      PreviewGrid(
        VideoGridContent.Videos,
        videos = previewVideos(15),
        onShelf = setOf(3),
        selection = previewSelection(emptyList(), PickLimits(0, 0, null), PickNote.Tap),
      ),
      PreviewGrid(
        VideoGridContent.Videos,
        videos = previewVideos(15),
        onShelf = setOf(3),
        selection = previewSelection(some, PickLimits(0, 3, null), PickNote.None),
      ),
      PreviewGrid(
        VideoGridContent.Videos,
        videos = previewVideos(15),
        selection =
          previewSelection(
            listOf(1, 4, 0, 2, 5, 3, 7, 6, 9, 8, 11, 10),
            PickLimits(0, 12, null),
            PickNote.TapeFull,
          ),
      ),
      PreviewGrid(
        VideoGridContent.Videos,
        videos = previewVideos(15),
        selection = previewSelection(listOf(1, 4), PickLimits(0, 2, 4), PickNote.ShelfFull),
      ),
      PreviewGrid(
        VideoGridContent.Videos,
        videos = previewVideos(15),
        selection = previewSelection(listOf(1, 2, 4), PickLimits(0, 3, null), PickNote.InCloud, cloud = 1),
      ),
      PreviewGrid(
        VideoGridContent.Videos,
        sharedRow = true,
        videos = previewVideos(15),
        selection = previewSelection(some, PickLimits(0, 3, null), PickNote.None),
      ),
      PreviewGrid(
        VideoGridContent.Videos,
        videos = previewVideos(15),
        selection = previewSelection(listOf(0), PickLimits(0, 1, null), PickNote.None),
        overLimit = PreviewOver,
      ),
      PreviewGrid(
        VideoGridContent.Videos,
        videos = previewVideos(15),
        onShelf = setOf(3),
        selection =
          previewSelection(
            picked = listOf(1, 4),
            limits = PickLimits(4, 2, null),
            note = PickNote.None,
            target = GridTarget("Lake weekend", 4),
            onTape = setOf(0, 3, 6, 7),
          ),
      ),
    )
}

@Preview(widthDp = PhonePreviewWidth, heightDp = PhonePreviewHeight)
@Composable
private fun VideoGridScreenPreview(
  @PreviewParameter(VideoGridProvider::class) grid: PreviewGrid,
) {
  Theme {
    PreviewScreen(grid)
  }
}

@Preview(widthDp = TabletPreviewWidth, heightDp = TabletPreviewHeight)
@Composable
private fun VideoGridTabletPreview() {
  Theme {
    PreviewScreen(
      PreviewGrid(
        VideoGridContent.Videos,
        videos = previewVideos(30),
        selection = previewSelection(listOf(1, 4, 0), PickLimits(0, 3, null), PickNote.None),
      ),
    )
  }
}

@Preview(widthDp = LandscapePreviewWidth, heightDp = LandscapePreviewHeight)
@Composable
private fun VideoGridLandscapePreview() {
  Theme {
    PreviewScreen(
      PreviewGrid(
        VideoGridContent.Videos,
        videos = previewVideos(30),
        selection = previewSelection(listOf(1, 4, 0), PickLimits(0, 3, null), PickNote.None),
      ),
    )
  }
}

@Composable
private fun PreviewScreen(grid: PreviewGrid) {
  VideoGridScreen(
    content = grid.content,
    sharedRow = grid.sharedRow,
    sections = gridSections(grid.videos, TimeZone.UTC),
    onShelf = grid.onShelf.associate { grid.videos[it].id to TapeId("tape-$it") },
    opening = grid.opening?.let { grid.videos[it].id },
    adding = grid.adding,
    nextSleeve = Sleeve.Magenta,
    selection = grid.selection,
    overLimit = grid.overLimit,
    thumbnail = { _, _ -> null },
    leftOff = PreviewLeftOffs,
    inCloud = { false },
    zone = TimeZone.UTC,
    dispatcher = {},
  )
}

private const val PhonePreviewWidth = 390
private const val PhonePreviewHeight = 844
private const val TabletPreviewWidth = 1280
private const val TabletPreviewHeight = 800
private const val LandscapePreviewWidth = 844
private const val LandscapePreviewHeight = 390

/** Left-off videos that read at once, for previews and the gallery. */
internal object PreviewLeftOffs : LeftOffReader {
  override suspend fun facts(video: VideoRef) = LeftOffFacts(3.minutes, Instant.parse("2026-10-03T10:00:00Z"))

  override suspend fun picture(
    video: VideoRef,
    heightPx: Int,
  ): ImageBitmap? = null

  override fun release() = Unit
}

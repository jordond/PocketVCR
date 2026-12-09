package com.pocketvcr.feature.library.ui.grid.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.grid.GridSection
import com.pocketvcr.feature.library.ui.grid.GridSelection
import com.pocketvcr.feature.library.ui.grid.VideoGridAction
import com.pocketvcr.ui.sleeve.adaptiveColumns
import com.pocketvcr.ui.sleeve.color
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.datetime.TimeZone

@Composable
internal fun VideoGrid(
  sections: List<GridSection>,
  sharedRow: Boolean,
  inlineHeader: Boolean,
  onShelf: Map<DeviceVideoId, TapeId>,
  opening: DeviceVideoId?,
  nextSleeve: Sleeve,
  selection: GridSelection,
  top: Dp,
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
  val scope = rememberCoroutineScope()
  val after = Theme.spacing.xl + bottom
  val bounds =
    with(density) {
      SweepBounds(
        start = side.toPx(),
        top = top.toPx(),
        bottom = after.toPx(),
        edge = Theme.sizes.touchTarget.toPx() * SweepEdgeTargets,
        step = SweepStep.toPx(),
      )
    }

  LaunchedEffect(state, sections) {
    snapshotFlow {
      val info = state.layoutInfo
      (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - NearEndItems
    }.collect { near -> if (near) dispatcher(VideoGridAction.NearEnd) }
  }

  BoxWithConstraints(Modifier.fillMaxSize()) {
    val columns = videoColumns(maxWidth, side, gap)
    val thumbnailPx = with(density) { ((maxWidth - side * 2 - gap * (columns - 1)) / columns).roundToPx() }
    LazyVerticalGrid(
      columns = GridCells.Fixed(columns),
      state = state,
      modifier =
        Modifier.fillMaxSize().sweepPicks(
          grid = state,
          scope = scope,
          cellType = CellType,
          bounds = bounds,
          onSweep = { dispatcher(VideoGridAction.Sweep(it)) },
        ),
      contentPadding = PaddingValues(start = side, top = top, end = side, bottom = after),
      verticalArrangement = Arrangement.spacedBy(gap),
      horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
      item(key = HeaderKey, span = { GridItemSpan(maxLineSpan) }, contentType = HeaderType) {
        GridHeader(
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
          GridSharedRow(dispatcher)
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
            onStart = { dispatcher(VideoGridAction.Sweep(video.id)) },
            onClick = {
              dispatcher(
                if (selection.selecting) VideoGridAction.Pick(video.id) else VideoGridAction.Open(video.id),
              )
            },
          )
        }
      }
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

// Never fewer than three.
@Composable
private fun videoColumns(
  width: Dp,
  side: Dp,
  gap: Dp,
): Int = adaptiveColumns(width.value, side.value, gap.value, Theme.sizes.gridCellMin.value, FewestColumns)

// In rotation so no two neighbours match.
private fun bandColor(index: Int): SleeveColor = SleeveColor.entries[index.coerceAtLeast(0) % SleeveColor.entries.size]

private const val FewestColumns = 3
private const val SweepEdgeTargets = 1.5f
private val SweepStep = 8.dp
private const val NearEndItems = 30
private const val HeaderKey = "grid-header"
private const val SharedRowKey = "grid-shared-row"
private const val HeaderType = "header"
private const val SharedRowType = "shared-row"
private const val HeadingType = "heading"
private const val CellType = "cell"

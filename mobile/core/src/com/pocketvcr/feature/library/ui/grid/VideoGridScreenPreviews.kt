package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.library.DeviceVideo
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.library.PagePhase
import com.pocketvcr.core.model.tape.DefaultTapeFrame
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.feature.library.ui.previewLeftOffs
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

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

private fun previewId(index: Int) = DeviceVideoId("video-$index")

// A null guestShelf is a member's shelf. The first cloud of the picked are only in iCloud.
private fun previewGrid(
  videos: Int = 0,
  phase: PagePhase = PagePhase.Loaded,
  slow: Boolean = false,
  access: LibraryAccess = LibraryAccess.Full,
  onShelf: Set<Int> = emptySet(),
  opening: Int? = null,
  adding: Boolean = false,
  selecting: Boolean = false,
  picked: List<Int> = emptyList(),
  guestShelf: Int? = null,
  cloud: Int = 0,
  target: Tape? = null,
  onTape: Set<Int> = emptySet(),
  overLimit: OverLimit? = null,
): VideoGridModel.State {
  val shown = previewVideos(videos)
  return VideoGridModel.State(
    phase = phase,
    slow = slow,
    access = access,
    videos = shown,
    sections = gridSections(shown, TimeZone.UTC),
    total = shown.size,
    onShelf = onShelf.associate { shown[it].id to TapeId("tape-$it") },
    adding = adding,
    opening = opening?.let { shown[it].id },
    nextSleeve = Sleeve.Magenta,
    selecting = selecting,
    picked = picked.map(::previewId),
    target = target?.let(::AddTarget),
    onTape = onTape.mapTo(mutableSetOf(), ::previewId),
    member = guestShelf == null,
    shelfVideos = guestShelf ?: 0,
    inCloud = picked.take(cloud).mapTo(mutableSetOf(), ::previewId),
    overLimit = overLimit,
  )
}

private fun previewTape(
  name: String,
  videos: Int,
) = Tape(
  id = TapeId("tape"),
  name = name,
  parts = List(videos) { wholeVideo(PartId("part-$it"), VideoRef.Uri("content://video/$it"), 1.minutes) },
  frame = DefaultTapeFrame,
  addedAt = Instant.parse("2026-11-13T16:05:00Z"),
  sleeve = Sleeve.Teal,
)

private fun previewOver() =
  OverLimit(
    bound = PickBound.Tape,
    limit = 12,
    fit = 12,
    leftOff = List(2) { VideoRef.Uri("content://left/$it") },
    proceed = OverLimitProceed.Nothing,
  )

private class VideoGridProvider : PreviewParameterProvider<VideoGridModel.State> {
  private val some = listOf(1, 4, 0)

  override val values =
    sequenceOf(
      previewGrid(videos = 20, onShelf = setOf(1, 4)),
      previewGrid(videos = 5, access = LibraryAccess.Limited, opening = 2, adding = true),
      previewGrid(videos = 5, adding = true),
      previewGrid(phase = PagePhase.Loading, slow = true),
      previewGrid(access = LibraryAccess.Limited),
      previewGrid(access = LibraryAccess.None),
      previewGrid(phase = PagePhase.Failed),
      previewGrid(videos = 15, onShelf = setOf(3), selecting = true),
      previewGrid(videos = 15, onShelf = setOf(3), selecting = true, picked = some),
      previewGrid(videos = 15, selecting = true, picked = listOf(1, 4, 0, 2, 5, 3, 7, 6, 9, 8, 11, 10)),
      previewGrid(videos = 15, selecting = true, picked = listOf(1, 4), guestShelf = 4),
      previewGrid(videos = 15, selecting = true, picked = listOf(1, 2, 4), cloud = 1),
      previewGrid(videos = 15, access = LibraryAccess.Limited, selecting = true, picked = some),
      previewGrid(videos = 15, selecting = true, picked = listOf(0), overLimit = previewOver()),
      previewGrid(
        videos = 15,
        onShelf = setOf(3),
        selecting = true,
        picked = listOf(1, 4),
        target = previewTape("Lake weekend", videos = 4),
        onTape = setOf(0, 3, 6, 7),
      ),
    )
}

@WindowPreviews
@Composable
private fun VideoGridScreenPreview(
  @PreviewParameter(VideoGridProvider::class) grid: VideoGridModel.State,
) {
  PreviewTheme { PreviewScreen(grid) }
}

@LargeTextPreview
@Composable
private fun VideoGridScreenLargeTextPreview() {
  PreviewTheme {
    PreviewScreen(previewGrid(videos = 15, onShelf = setOf(3), selecting = true, picked = listOf(1, 4, 0)))
  }
}

@Preview(widthDp = PreviewSizes.LandscapeWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun VideoGridScreenLandscapePreview() {
  PreviewTheme { PreviewScreen(previewGrid(videos = 30, selecting = true, picked = listOf(1, 4, 0))) }
}

@Composable
private fun PreviewScreen(grid: VideoGridModel.State) {
  VideoGridScreen(
    state = grid,
    readers = GridReaders(thumbnail = { _, _ -> null }, inCloud = { false }, leftOff = previewLeftOffs()),
    zone = TimeZone.UTC,
    dispatcher = {},
  )
}

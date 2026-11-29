package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.model.library.DeviceVideo
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.library.PagePhase
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.add.AddTapeOutcome
import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef

internal fun List<DeviceVideo>.among(
  held: Set<VideoKey>,
  key: (VideoRef) -> VideoKey,
): Set<DeviceVideoId> = filter { key(it.video) in held }.mapTo(mutableSetOf()) { it.id }

internal fun List<DeviceVideo>.tapesAmong(
  tapes: Map<VideoKey, TapeId>,
  key: (VideoRef) -> VideoKey,
): Map<DeviceVideoId, TapeId> = mapNotNull { video -> tapes[key(video.video)]?.let { video.id to it } }.toMap()

internal val AddTapeOutcome.event: VideoGridModel.Event
  get() =
    when (this) {
      is AddTapeOutcome.Added -> VideoGridModel.Event.Taped(tape.id)
      is AddTapeOutcome.Existing -> VideoGridModel.Event.Play(tape.id)
      AddTapeOutcome.Unreadable -> VideoGridModel.Event.Unreadable
      AddTapeOutcome.ShelfFull -> VideoGridModel.Event.OpenGate(Gate.Shelf)
    }

/**
 * Leaves out picks being taped: the shelf counts them as soon as the add is stored, so they are not
 * counted twice.
 */
internal val VideoGridModel.State.limits: PickLimits
  get() =
    PickLimits(
      onTape = target?.tape?.parts?.size ?: 0,
      picked = if (taping != null) 0 else picked.size,
      guestShelf = if (member) null else shelfVideos,
    )

internal val VideoGridModel.State.note: PickNote
  get() =
    when {
      limits.shelfFull -> PickNote.ShelfFull
      limits.tapeFull -> PickNote.TapeFull
      inCloud.isNotEmpty() -> PickNote.InCloud
      picked.isEmpty() -> PickNote.Tap
      else -> PickNote.None
    }

internal val VideoGridModel.State.action: PickAction
  get() =
    when {
      picked.isEmpty() -> PickAction.None
      target != null -> PickAction.Add(picked.size)
      else -> PickAction.Put(picked.size)
    }

internal val VideoGridModel.State.content: VideoGridContent
  get() =
    when {
      phase == PagePhase.Failed -> VideoGridContent.Failed
      phase == PagePhase.Loading -> if (slow) VideoGridContent.Spinner else VideoGridContent.Blank
      access == LibraryAccess.None || access == LibraryAccess.PickerOnly -> VideoGridContent.Refused
      videos.isEmpty() -> VideoGridContent.Empty
      else -> VideoGridContent.Videos
    }

internal val VideoGridModel.State.showsSharedRow: Boolean
  get() =
    access == LibraryAccess.Limited &&
      (content == VideoGridContent.Videos || content == VideoGridContent.Empty)

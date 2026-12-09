package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.model.library.DeviceVideo
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.State
import com.pocketvcr.feature.library.ui.label.LabelMakerModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration

/**
 * Runs the preview sheet for the grid: opens it on picks, plays them, takes the name and sleeve, and
 * hands the picks to [shelving] or [tapings] on Tape it.
 */
internal class GridPreviewing(
  players: TapePlayerFactory,
  private val scope: CoroutineScope,
  private val state: StateFlow<State>,
  private val updateState: ((State) -> State) -> Unit,
  private val emit: (Event) -> Unit,
  private val readers: PreviewReaders,
  private val tapeOf: (VideoRef) -> TapeId?,
  private val shelving: GridShelving,
  private val tapings: GridTaping,
) {
  private val playing = GridPreviewPlayer(players, scope, preview = { state.value.preview }, update = ::update)

  val player: StateFlow<TapePlayer?> = playing.player

  val position: StateFlow<Duration> = playing.position

  // Counts the sheets opened, so the reads for one that closed do not reach the next.
  private var opened = 0

  // Set once the user picks what shows, so the reads do not move the sheet from it.
  private var moved = false

  /**
   * Opens the sheet on a tapped [video]. A guest whose shelf is full meets the gate instead.
   */
  fun openTap(video: DeviceVideo) {
    if (refusedForShelf()) return
    open(listOf(PreviewPick.of(video)), PreviewFrom.Tap)
  }

  fun openSelection(videos: List<DeviceVideo>) = open(videos.map(PreviewPick::of), PreviewFrom.Selection)

  /**
   * Plays the tape one browsed video is already, as a tap does. A guest whose shelf is full meets the
   * gate before the sheet.
   */
  fun openBrowsed(videos: List<VideoRef>) {
    if (videos.size == 1) {
      tapeOf(videos.single())?.let { tape ->
        emit(Event.Play(tape))
        return
      }
    }
    if (refusedForShelf()) return
    val listed = state.value.videos
    val picks =
      videos.map { ref ->
        listed.firstOrNull { it.video == ref }?.let(PreviewPick::of) ?: PreviewPick(ref, null, null, null)
      }
    open(picks, PreviewFrom.Browse)
  }

  private fun refusedForShelf(): Boolean {
    if (!state.value.limits
        .copy(picked = 0)
        .shelfFull
    ) {
      return false
    }
    tapings.end(Event.OpenGate(Gate.Shelf))
    return true
  }

  /**
   * Opens the sheet on [picks] and plays the first as soon as it is known to be on the device. The
   * rest are read meanwhile: the shape of each, what the grid does not know of it, and whether it is
   * only in iCloud.
   */
  private fun open(
    picks: List<PreviewPick>,
    from: PreviewFrom,
  ) {
    val mine = ++opened
    moved = false
    updateState { it.copy(preview = GridPreview(picks, from, sleeve = it.nextSleeve, opened = mine)) }
    scope.launch {
      val firstInCloud = readers.inCloud(picks.first().ref)
      if (mine != opened) return@launch
      update { preview -> preview.with(listOf(preview.picks.first().copy(inCloud = firstInCloud))) }
      if (!moved) playing.show(0)
      val read = picks.mapIndexed { index, pick -> async { read(pick, if (index == 0) firstInCloud else null) } }
      val picked = read.awaitAll()
      if (mine != opened) return@launch
      update { it.with(picked) }
      val preview = state.value.preview ?: return@launch
      if (moved || !firstInCloud) return@launch
      val playable = preview.picks.indexOfFirst { !it.inCloud }
      if (playable < 0) return@launch
      update { it.copy(showing = playable, playing = true) }
      playing.show(playable)
    }
  }

  // A video only in iCloud is not probed, since that would download it.
  private suspend fun read(
    pick: PreviewPick,
    knownInCloud: Boolean?,
  ): PreviewPick {
    val cloud = knownInCloud ?: readers.inCloud(pick.ref)
    if (cloud) {
      if (pick.id != null) return pick.copy(inCloud = true)
      val facts = readers.facts(pick.ref)
      return pick.copy(inCloud = true, length = facts.length, shotAt = facts.recordedAt)
    }
    val info = readers.probe(pick.ref)
    val size = info?.displaySize?.takeIf { it.width > 0 && it.height > 0 }
    val known = pick.copy(inCloud = false, aspect = size?.let { it.width.toFloat() / it.height })
    if (pick.id != null) return known
    return known.copy(length = info?.duration, shotAt = readers.shotAt(pick.ref))
  }

  private fun GridPreview.with(read: List<PreviewPick>): GridPreview {
    val byRef = read.associateBy { it.ref }
    return copy(picks = picks.map { byRef[it.ref] ?: it })
  }

  private fun update(change: (GridPreview) -> GridPreview) {
    updateState { state -> state.preview?.let { state.copy(preview = change(it)) } ?: state }
  }

  fun showPick(
    index: Int,
    at: Duration,
  ) {
    val preview = state.value.preview ?: return
    if (index !in preview.picks.indices) return
    moved = true
    if (index == preview.showing && !preview.shown.inCloud) {
      playing.seek(at)
      return
    }
    update { it.copy(showing = index, playing = true) }
    playing.show(index, at)
  }

  fun seek(at: Duration) = playing.seek(at)

  /**
   * Takes pick [index] off the sheet, and off the picks of a selection. The last pick stays.
   */
  fun removePick(index: Int) {
    val preview = state.value.preview ?: return
    if (preview.picks.size <= 1 || index !in preview.picks.indices) return
    moved = true
    val removed = preview.picks[index]
    val showing =
      when {
        index < preview.showing -> preview.showing - 1
        index == preview.showing -> preview.showing.coerceAtMost(preview.picks.size - 2)
        else -> preview.showing
      }
    updateState { state ->
      val id = removed.id
      state.copy(
        preview = state.preview?.copy(picks = preview.picks - removed, showing = showing),
        picked = if (id == null) state.picked else state.picked - id,
        inCloud = if (id == null) state.inCloud else state.inCloud - id,
      )
    }
    if (index == preview.showing) playing.show(showing)
  }

  fun setName(name: String) = update { it.copy(name = name.take(LabelMakerModel.MaxNameLength)) }

  fun setSleeve(sleeve: Sleeve) = update { it.copy(sleeve = sleeve) }

  fun togglePlay() {
    val preview = state.value.preview ?: return
    if (preview.playing) {
      pause()
    } else {
      update { it.copy(playing = true) }
      playing.play()
    }
  }

  /**
   * Pauses the picture, as when the app goes behind, where it would go on making sound.
   */
  fun pause() {
    if (state.value.preview?.playing != true) return
    update { it.copy(playing = false) }
    playing.pause()
  }

  /**
   * Closes the sheet and leaves the grid as it was, picks and all.
   */
  fun close() {
    if (state.value.preview == null) return
    release()
    updateState { it.copy(preview = null) }
    tapings.leaveIfRefused()
  }

  /**
   * Makes the tape of the sheet's picks with its name and sleeve. The sheet goes first, so the taping
   * flies the pictures from the cells as a tap did.
   */
  fun tape() {
    val preview = state.value.preview ?: return
    release()
    val label = preview.label
    updateState { it.copy(preview = null, newLabel = label) }
    if (preview.picks.size > 1) {
      tapings.start(preview.picks.map { it.ref }, null, label)
      return
    }
    val only = preview.picks.single()
    val reuse = if (preview.reusesTape) TapeReuse.Reuse else TapeReuse.Never
    updateState { it.copy(adding = true, opening = only.id) }
    shelving.shelve(only.ref, reuse, label)
  }

  fun release() {
    opened++
    playing.close()
  }
}

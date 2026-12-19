package com.pocketvcr.core.domain.tape.play

import androidx.compose.ui.unit.IntSize
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.ktx.mapConcurrently
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.fitted
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.play.PlayWait
import com.pocketvcr.core.model.tape.play.PlaybackOutcome
import com.pocketvcr.core.model.tape.play.ProbesAtOnce
import com.pocketvcr.core.model.tape.playable
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.prepare.HeldCopy
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.copyRule
import com.pocketvcr.core.model.tape.prepare.fractionDone
import com.pocketvcr.core.model.tape.prepare.needsCopy
import com.pocketvcr.core.model.tape.video.VideoInfo
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.copies.TapeCopies
import com.pocketvcr.core.platform.media.copies.heldOffDevice
import com.pocketvcr.core.platform.media.infoOrNull
import com.pocketvcr.core.platform.video.DownloadProgress
import com.pocketvcr.core.platform.video.VideoDownloads
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.flow.onEach

private val Log = Logger.withTag("ResolvePlayback")

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultResolvePlayback(
  private val prober: VideoProber,
  private val downloads: VideoDownloads,
  private val copies: TapeCopies,
  private val prepare: PrepareParts,
  private val availability: TapeAvailability,
) : ResolvePlayback {
  private sealed interface Copy {
    data class Found(
      val file: VideoRef,
      val size: IntSize?,
    ) : Copy

    data class Failed(
      val error: MediaError,
    ) : Copy
  }

  override suspend fun invoke(
    tape: Tape,
    wait: (PlayWait?) -> Unit,
  ): PlaybackOutcome {
    val loss = availability.lost(tape)
    val copyOnly = heldOffDevice(tape.parts.filter { it.id in loss.copyOnly })
    // A copy that does not play leaves its part with nothing to play, as one gone.
    val gone = loss.gone + (loss.copyOnly - copyOnly.keys)
    val failures = linkedMapOf<PartId, MediaError>()
    val playable = tape.playable(gone)
    val away = notOnTheDevice(playable.filter { it.id !in copyOnly })
    val offDevice = copyOnly + heldOffDevice(playable.filter { it.id in away })
    val fetched = playable.filter { it.id !in offDevice }
    fetched.forEach { part ->
      if (part.id in away && !downloaded(part.video, wait)) failures[part.id] = MediaError.Unreadable
    }
    val infos = probed(fetched.filter { it.id !in failures })
    infos.forEach { (part, info) -> if (info == null) failures[part.id] = MediaError.Unreadable }
    val reading = infos.mapNotNull { (part, info) -> info?.let { part to it } }.toMap()

    val copied = reading.filter { (part, info) -> tape.parts.copyRule(part).needsCopy(info) }
    val kept = storedCopies(copied)
    val files = kept.toMutableMap()
    for (part in copied.keys) {
      if (part.id in files) continue
      when (val made = remade(tape, part, wait)) {
        is Copy.Found -> {
          files[part.id] = made
        }
        is Copy.Failed -> {
          if (made.error == MediaError.Interrupted) return PlaybackOutcome.Failed(MediaError.Interrupted)
          failures[part.id] = made.error
        }
      }
    }

    val read = reading.keys.filter { it.id !in failures }
    val playing = playable.filter { it.id in offDevice || it in read }
    if (playing.isEmpty()) return PlaybackOutcome.Failed(failures.values.firstOrNull() ?: MediaError.Unreadable)
    val lengths = playing.associate { it.id to (offDevice[it.id]?.length ?: reading.getValue(it).duration) }
    val parts =
      playing.map { part ->
        val length = lengths.getValue(part.id)
        offDevice[part.id]?.playing(part)
          ?: files[part.id]?.let { PartToPlay.copy(part, it.file, it.size, length) }
          ?: PartToPlay.original(part.fitted(length))
      }
    return PlaybackOutcome.Ready(
      parts = parts,
      gone = gone,
      unplayed = failures.keys,
      outside = loss.outside,
      probed = lengths,
      sizes = read.filter { it.displaySize == null }.associate { it.id to reading.getValue(it).displaySize },
    )
  }

  // Asks of each video once, a few at a time, and the rest goes by that answer.
  private suspend fun notOnTheDevice(parts: List<TapePart>): Set<PartId> =
    parts
      .mapConcurrently(ProbesAtOnce) { part -> part.id.takeIf { downloads.pending(part.video) != null } }
      .filterNotNullTo(mutableSetOf())

  /**
   * Gives the copies of the videos not on the device ([away]), which play without their videos: fetching a video only
   * to find its copy would make a tape whose copies are all here wait for iCloud, and not play at all with no network.
   * That holds whatever the tape's rule, so a tape of one whole video that has a copy, as one over 1080p does, plays it
   * too. A video that is gone with its copy held plays its copy the same way.
   */
  private suspend fun heldOffDevice(away: List<TapePart>): Map<PartId, HeldCopy> =
    away.mapNotNull { part -> copies.heldOffDevice(part, prober)?.let { part.id to it } }.toMap()

  // A video that does not read has no info.
  private suspend fun probed(parts: List<TapePart>): Map<TapePart, VideoInfo?> =
    parts.mapConcurrently(ProbesAtOnce) { part -> part to probe(part.video) }.toMap()

  // A probe that throws leaves that one video unplayed, and not the others.
  private suspend fun probe(video: VideoRef): VideoInfo? =
    nullOnFailure(
      Log,
      "A video's probe failed",
      Severity.Debug,
    ) { prober.infoOrNull(video) }

  private suspend fun storedCopies(parts: Map<TapePart, VideoInfo>): Map<PartId, Copy.Found> =
    parts.entries
      .mapConcurrently(ProbesAtOnce) { (part, info) -> part.id to stored(part.video, info) }
      .mapNotNull { (id, found) -> found?.let { id to it } }
      .toMap()

  // The takeover waits for this. False when the video cannot be brought onto the device.
  private suspend fun downloaded(
    video: VideoRef,
    wait: (PlayWait?) -> Unit,
  ): Boolean {
    wait(PlayWait.Downloading(fraction = 0f))
    try {
      return downloads
        .download(video)
        .onEach { if (it is DownloadProgress.Running) wait(PlayWait.Downloading(it.fraction)) }
        .lastOrNull() == DownloadProgress.Finished
    } finally {
      wait(null)
    }
  }

  // Null when the copy does not play, and then it is deleted.
  private suspend fun stored(
    video: VideoRef,
    info: VideoInfo,
  ): Copy.Found? {
    val file = copies.find(video, info) ?: return null
    val info = prober.infoOrNull(file)
    if (info == null) copies.delete(video)
    return info?.let { Copy.Found(file, it.displaySize) }
  }

  /**
   * Asks [PrepareParts.copyFor] for the copy again, which makes it once however many ask, behind the queue and an
   * export, and tells [wait] how far it is. Leaving stops the copy only when no other asker is left.
   */
  private suspend fun remade(
    tape: Tape,
    part: TapePart,
    wait: (PlayWait?) -> Unit,
  ): Copy {
    val shown = ShownWait(wait)
    try {
      return when (val made = prepare.copyFor(tape.id, part, progress = shown::report)) {
        is CopyOutcome.Prepared -> Copy.Found(made.copy, made.size)
        is CopyOutcome.Failed -> Copy.Failed(made.reason)
      }
    } finally {
      wait(null)
    }
  }
}

// Never takes a shown figure back, as a joined stream may say Waiting again.
private class ShownWait(
  private val wait: (PlayWait?) -> Unit,
) {
  private val shown = MutableStateFlow<PlayWait?>(null)

  fun report(step: PrepareProgress) {
    val next =
      when (step) {
        PrepareProgress.Waiting -> PlayWait.Waiting.takeIf { shown.value == null }
        is PrepareProgress.Downloading -> step.fractionDone?.let { PlayWait.Downloading(it) }
        is PrepareProgress.Copying -> step.fractionDone?.let { PlayWait.Copying(it) }
        PrepareProgress.Ready, PrepareProgress.Stopped, is PrepareProgress.Failed -> null
      } ?: return
    while (true) {
      val before = shown.value
      if (next.goesBackFrom(before)) return
      if (shown.compareAndSet(before, next)) break
    }
    wait(next)
  }
}

private fun PlayWait.goesBackFrom(shown: PlayWait?): Boolean =
  when (this) {
    PlayWait.Waiting -> false
    is PlayWait.Downloading -> shown is PlayWait.Downloading && fraction < shown.fraction
    is PlayWait.Copying -> shown is PlayWait.Copying && fraction < shown.fraction
  }

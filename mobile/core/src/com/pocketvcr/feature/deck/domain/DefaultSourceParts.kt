package com.pocketvcr.feature.deck.domain

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.PlayWait
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.ProbesAtOnce
import com.pocketvcr.core.domain.tape.SourceParts
import com.pocketvcr.core.domain.tape.SourcedTape
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.copyRule
import com.pocketvcr.core.domain.tape.fitted
import com.pocketvcr.core.domain.tape.fractionDone
import com.pocketvcr.core.domain.tape.needsCopy
import com.pocketvcr.core.domain.tape.playable
import com.pocketvcr.core.platform.files.DownloadProgress
import com.pocketvcr.core.platform.files.VideoAccess
import com.pocketvcr.core.platform.files.VideoDownloads
import com.pocketvcr.core.platform.media.HeldCopy
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.TapeCopies
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.heldOffDevice
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultSourceParts(
  private val prober: VideoProber,
  private val downloads: VideoDownloads,
  private val copies: TapeCopies,
  private val prepare: PrepareParts,
  private val access: VideoAccess,
) : SourceParts {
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
  ): SourcedTape {
    val lost = access.missing(tape.parts.map { it.video })
    val gone = tape.parts.filter { it.video in lost }.mapTo(mutableSetOf()) { it.id }
    val outside =
      if (access.libraryLimited()) {
        tape.parts.filter { it.id in gone && access.mayBeOutsideSelection(it.video) }.mapTo(mutableSetOf()) { it.id }
      } else {
        emptySet()
      }
    val failures = linkedMapOf<PartId, MediaError>()
    val away = notOnTheDevice(tape.playable(gone))
    val offDevice = heldOffDevice(tape.playable(gone).filter { it.id in away })
    val fetched = tape.playable(gone).filter { it.id !in offDevice }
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
          if (made.error == MediaError.Interrupted) return SourcedTape.Failed(MediaError.Interrupted)
          failures[part.id] = made.error
        }
      }
    }

    val read = reading.keys.filter { it.id !in failures }
    val playing = tape.playable(gone).filter { it.id in offDevice || it in read }
    if (playing.isEmpty()) return SourcedTape.Failed(failures.values.firstOrNull() ?: MediaError.Unreadable)
    val lengths = playing.associate { it.id to (offDevice[it.id]?.length ?: reading.getValue(it).duration) }
    val parts =
      playing.map { part ->
        val length = lengths.getValue(part.id)
        offDevice[part.id]?.playing(part)
          ?: files[part.id]?.let { PartToPlay.copy(part, it.file, it.size, length) }
          ?: PartToPlay.original(part.fitted(length))
      }
    return SourcedTape.Ready(
      parts = parts,
      gone = gone,
      unplayed = failures.keys,
      outside = outside,
      probed = lengths,
      sizes = read.filter { it.displaySize == null }.associate { it.id to reading.getValue(it).displaySize },
    )
  }

  /** The videos that are not on the device. Each is asked of once, a few at a time, and the answer is what the rest goes by. */
  private suspend fun notOnTheDevice(parts: List<TapePart>): Set<PartId> {
    val permits = Semaphore(ProbesAtOnce)
    return coroutineScope {
      parts
        .map { part -> async { part.id.takeIf { permits.withPermit { downloads.pending(part.video) } != null } } }
        .awaitAll()
        .filterNotNullTo(mutableSetOf())
    }
  }

  /**
   * The copies of the videos that are not on the device ([away]), which play without their videos:
   * fetching a video only to find its copy would make a tape whose copies are all here wait for
   * iCloud, and not play at all with no network. That holds whatever the tape's rule, so a tape of
   * one whole video that has a copy, as one over 1080p does, plays it too.
   */
  private suspend fun heldOffDevice(away: List<TapePart>): Map<PartId, HeldCopy> =
    away.mapNotNull { part -> copies.heldOffDevice(part, prober)?.let { part.id to it } }.toMap()

  /** Each video is probed once, a few at a time. A video that does not read has no info. */
  private suspend fun probed(parts: List<TapePart>): Map<TapePart, VideoInfo?> {
    val permits = Semaphore(ProbesAtOnce)
    return coroutineScope {
      parts
        .map { part ->
          async { part to permits.withPermit { probe(part.video) } }
        }.awaitAll()
        .toMap()
    }
  }

  /** A probe that throws leaves that one video unplayed, and not the others. */
  private suspend fun probe(video: VideoRef): VideoInfo? =
    try {
      (prober.probe(video) as? ProbeOutcome.Playable)?.info
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      null
    }

  private suspend fun storedCopies(parts: Map<TapePart, VideoInfo>): Map<PartId, Copy.Found> {
    val permits = Semaphore(ProbesAtOnce)
    return coroutineScope {
      parts
        .map { (part, info) -> async { part.id to permits.withPermit { stored(part.video, info) } } }
        .awaitAll()
        .mapNotNull { (id, found) -> found?.let { id to it } }
        .toMap()
    }
  }

  /** Brings [video], which is not on the device, onto it, which the takeover waits for. False when it cannot be. */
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

  /** The copy of [video] that is kept for it as it is now, when it plays. One that does not play is deleted. */
  private suspend fun stored(
    video: VideoRef,
    info: VideoInfo,
  ): Copy.Found? {
    val file = copies.find(video, info) ?: return null
    val probed = prober.probe(file) as? ProbeOutcome.Playable
    if (probed == null) copies.delete(video)
    return probed?.let { Copy.Found(file, it.info.displaySize) }
  }

  /**
   * Asks [PrepareParts.copyFor] for the copy again, which makes it once however many ask, behind
   * the queue and an export, and tells [wait] how far it is. Leaving stops the copy only when no
   * other asker is left, which [PrepareParts.copyFor] sees to.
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

/** Passes the steps of a copy on as [PlayWait], never taking a shown figure back, as a stream that is joined may say Waiting again. */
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

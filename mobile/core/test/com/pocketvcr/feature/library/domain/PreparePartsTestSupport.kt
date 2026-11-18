package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.domain.tape.CopyRule
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PrepareVideo
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLabels
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.platform.app.AppForeground
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.core.platform.background.BackgroundCover
import com.pocketvcr.core.platform.background.ExportBackground
import com.pocketvcr.core.platform.files.FakeVideoAccess
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.files.VideoAccess
import com.pocketvcr.core.platform.files.VideoDownloads
import com.pocketvcr.core.platform.media.FakeTapeLabels
import com.pocketvcr.core.platform.media.TapeCopies
import com.pocketvcr.core.platform.media.VideoProber
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Prepares each part, holding the ones in [gated] until [gate] is opened, saying Waiting first when [waitsFirst], and says which ran and which were stopped while held. */
internal class Gated(
  private val repository: TapeRepository,
  val gated: MutableSet<PartId> = mutableSetOf(),
  val gate: CompletableDeferred<Unit> = CompletableDeferred(),
  private val waitsFirst: Boolean = false,
  private val onDone: (TapePart) -> Unit = {},
) : PrepareVideo {
  val ran = mutableListOf<PartId>()
  val stopped = mutableListOf<PartId>()

  /** The most runs of one part that were under way at once. */
  var mostAtOnce = 0
    private set

  private val running = mutableMapOf<PartId, Int>()

  override fun prepare(
    tape: TapeId,
    part: TapePart,
    rule: CopyRule,
    cover: BackgroundCover?,
  ): Flow<PrepareProgress> =
    flow {
      ran += part.id
      val now = (running[part.id] ?: 0) + 1
      running[part.id] = now
      mostAtOnce = maxOf(mostAtOnce, now)
      try {
        if (waitsFirst) emit(PrepareProgress.Waiting)
        emit(PrepareProgress.Copying(0.5f))
        if (part.id in gated) {
          try {
            gate.await()
          } catch (cancelled: CancellationException) {
            stopped += part.id
            throw cancelled
          }
        }
        repository.setReady(tape, part.id, true)
        onDone(part)
        emit(PrepareProgress.Ready)
      } finally {
        running[part.id] = (running[part.id] ?: 1) - 1
      }
    }
}

/** The queue as the app builds it, over fakes for what a test does not name. */
internal fun queueOf(
  prepare: PrepareVideo,
  repository: TapeRepository,
  copies: TapeCopies,
  prober: VideoProber,
  background: ExportBackground,
  scope: CoroutineScope,
  downloads: VideoDownloads = FakeVideoDownloads(),
  access: VideoAccess = FakeVideoAccess(),
  foreground: AppForeground = FakeAppForeground(),
  labels: TapeLabels = FakeTapeLabels(),
): DefaultPrepareParts =
  DefaultPrepareParts(
    prepare,
    repository,
    copies,
    prober,
    downloads,
    PrepareFailures(repository, access, downloads, labels),
    background,
    foreground,
    scope,
  )

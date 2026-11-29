package com.pocketvcr.core.domain.tape.prepare

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.tape.sleeve.FakeTapeLabels
import com.pocketvcr.core.domain.tape.sleeve.TapeLabels
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.BatchSummary
import com.pocketvcr.core.model.tape.prepare.CopyRule
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.app.AppForeground
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.core.platform.background.BackgroundCover
import com.pocketvcr.core.platform.background.BackgroundCovers
import com.pocketvcr.core.platform.background.FakeBackgroundCovers
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.media.copies.TapeCopies
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.core.platform.video.VideoAccess
import com.pocketvcr.core.platform.video.VideoDownloads
import com.pocketvcr.testing.videoInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.time.Duration.Companion.minutes

private val Length = 1.minutes

/**
 * Holds the parts in [gated] until [gate] opens, saying Waiting first when [waitsFirst].
 */
internal class GatedPrepareVideo(
  private val repository: TapeRepository,
  val gated: MutableSet<PartId> = mutableSetOf(),
  val gate: CompletableDeferred<Unit> = CompletableDeferred(),
  private val waitsFirst: Boolean = false,
  private val onDone: (TapePart) -> Unit = {},
) : PrepareVideo {
  val ran = mutableListOf<PartId>()
  val stopped = mutableListOf<PartId>()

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

/**
 * Fakes stand in for what a test does not name.
 */
internal fun queueOf(
  prepare: PrepareVideo,
  repository: TapeRepository,
  copies: TapeCopies,
  prober: VideoProber,
  background: BackgroundCovers,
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

abstract class PreparePartsTestBase {
  internal val repository = FakeTapeRepository()
  internal val prepare = FakePrepareVideo()
  internal val copies = FakeTapeCopies()
  internal val info = videoInfo(Length)
  internal val prober = FakeVideoProber(ProbeOutcome.Playable(info))
  internal val background = FakeBackgroundCovers()
  internal val foreground = FakeAppForeground()
  internal val downloads = FakeVideoDownloads()
  internal val access = FakeVideoAccess()
  internal val labels = FakeTapeLabels()

  internal fun file(name: String): VideoRef = VideoRef.File("$name.mp4")

  internal suspend fun tapeOf(
    vararg names: String,
    ready: Boolean = true,
  ): Tape {
    val tape = repository.addVideo(file(names.first()), Length)
    repository.addParts(tape.id, names.drop(1).map { NewPart(file(it), Length, recordedAt = null) })
    current(tape.id).parts.forEach { repository.setReady(tape.id, it.id, ready) }
    return current(tape.id)
  }

  internal fun current(id: TapeId): Tape = repository.current.single { it.id == id }

  internal fun TestScope.queue(
    with: PrepareVideo = prepare,
    over: TapeRepository = repository,
  ) = queueOf(with, over, copies, prober, background, backgroundScope, downloads, access, foreground, labels)
    .also { runCurrent() }

  internal suspend fun DefaultPrepareParts.addTo(
    tape: TapeId,
    vararg names: String,
  ): PrepareBatch? =
    add(tape) {
      repository.addParts(tape, names.map { NewPart(file(it), Length, recordedAt = null) })
      tape
    }

  internal fun TestScope.results(queue: DefaultPrepareParts): List<BatchSummary> {
    val seen = mutableListOf<BatchSummary>()
    backgroundScope.launch { queue.results.collect { seen += it } }
    runCurrent()
    return seen
  }

  /**
   * Stores a copy smaller than the video.
   */
  internal fun store(video: VideoRef) {
    copies.store(video, info)
    prober.outcomes[copies.copyOf(video)] = ProbeOutcome.Playable(info.copy(displaySize = IntSize(1280, 720)))
  }
}

package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.export.ExportActivity
import com.pocketvcr.core.domain.tape.CopyRule
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PrepareVideo
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.needsCopy
import com.pocketvcr.core.platform.background.BackgroundCover
import com.pocketvcr.core.platform.background.BackgroundJob
import com.pocketvcr.core.platform.background.ExportBackground
import com.pocketvcr.core.platform.files.DownloadProgress
import com.pocketvcr.core.platform.files.VideoDownloads
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.TapeCopies
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.isWholeCopyOf
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex

private const val UnfinishedCopy = "the copy ended without a result"

/**
 * A running export holds a video back as well as another video, since filmstrip would only queue
 * the copy behind it. The cover is the caller's when it holds one for several videos.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultPrepareVideo(
  private val repository: TapeRepository,
  private val downloads: VideoDownloads,
  private val prober: VideoProber,
  private val copies: TapeCopies,
  private val exports: ExportActivity,
  private val background: ExportBackground,
) : PrepareVideo {
  private val turn = Mutex()

  override fun prepare(
    tape: TapeId,
    part: TapePart,
    rule: CopyRule,
    cover: BackgroundCover?,
  ): Flow<PrepareProgress> =
    flow {
      if (!turn.tryLock()) {
        emit(PrepareProgress.Waiting)
        turn.lock()
      }
      var own: BackgroundCover? = null
      try {
        if (exports.writing.value) {
          emit(PrepareProgress.Waiting)
          exports.writing.first { !it }
        }
        val job = currentCoroutineContext().job
        if (cover == null) own = background.begin("", cancel = { job.cancel() }, BackgroundJob.Prepare)
        prepared(tape, part, rule, own)
      } finally {
        own?.end()
        turn.unlock()
      }
    }

  private suspend fun FlowCollector<PrepareProgress>.prepared(
    tape: TapeId,
    part: TapePart,
    rule: CopyRule,
    own: BackgroundCover?,
  ) {
    val video = part.video
    if (downloads.pending(video) != null && !downloaded(part, own)) {
      emit(PrepareProgress.Failed(MediaError.Unreadable))
      return
    }
    val info =
      when (val probed = prober.probe(video)) {
        is ProbeOutcome.Playable -> probed.info
        is ProbeOutcome.Unplayable -> return emit(PrepareProgress.Failed(probed.error))
      }
    if (part.displaySize == null) repository.setDisplaySize(part.id, info.displaySize)
    if (info.duration != part.sourceLength) repository.setSourceLength(part.id, info.duration)
    if (!rule.needsCopy(info)) return ready(tape, part)
    copies.find(video, info)?.let { stored ->
      if (whole(stored, info)) return ready(tape, part)
      copies.delete(video)
    }
    emit(PrepareProgress.Copying(0f))
    var last: ExportProgress? = null
    copies.make(video, info).collect { progress ->
      last = progress
      when (progress) {
        ExportProgress.Waiting -> {
          emit(PrepareProgress.Waiting)
        }
        ExportProgress.Started -> {
          emit(PrepareProgress.Copying(0f))
        }
        is ExportProgress.Running -> {
          own?.progress(progress.fraction)
          emit(PrepareProgress.Copying(progress.fraction))
        }
        else -> {
          Unit
        }
      }
    }
    when (val result = last) {
      is ExportProgress.Finished -> {
        if (whole(result.output, info)) {
          ready(tape, part)
        } else {
          copies.delete(video)
          emit(PrepareProgress.Failed(MediaError.Unreadable))
        }
      }
      is ExportProgress.Failed -> {
        emit(PrepareProgress.Failed(result.error))
      }
      else -> {
        emit(PrepareProgress.Failed(MediaError.Unknown(UnfinishedCopy)))
      }
    }
  }

  /** Whether [copy] plays and is as long as [source], within a few frames, so one cut short does not pass. */
  private suspend fun whole(
    copy: VideoRef,
    source: VideoInfo,
  ): Boolean = (prober.probe(copy) as? ProbeOutcome.Playable)?.info?.isWholeCopyOf(source) == true

  private suspend fun FlowCollector<PrepareProgress>.downloaded(
    part: TapePart,
    own: BackgroundCover?,
  ): Boolean {
    emit(PrepareProgress.Downloading(0f))
    var last: DownloadProgress? = null
    downloads.download(part.video).collect { progress ->
      last = progress
      if (progress is DownloadProgress.Running) {
        own?.progress(progress.fraction)
        emit(PrepareProgress.Downloading(progress.fraction))
      }
    }
    return last == DownloadProgress.Finished
  }

  private suspend fun FlowCollector<PrepareProgress>.ready(
    tape: TapeId,
    part: TapePart,
  ) {
    repository.setReady(tape, part.id, true)
    emit(PrepareProgress.Ready)
  }
}

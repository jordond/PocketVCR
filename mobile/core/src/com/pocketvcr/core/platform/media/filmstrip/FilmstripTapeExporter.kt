package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.ExportQuality
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.OnScreenText
import com.pocketvcr.core.platform.media.TapeExporter
import dev.jordond.filmstrip.Filmstrip
import dev.jordond.filmstrip.codec.AudioCodec
import dev.jordond.filmstrip.codec.VideoCodec
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.export.ExportSpec
import dev.jordond.filmstrip.export.ExportStatus
import dev.jordond.filmstrip.export.HdrMode
import dev.jordond.filmstrip.export.Verdict
import dev.jordond.filmstrip.media.MediaSource
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private const val UnnamedOutput = "the export has no output file"
private const val UnwritableOutput = "the export has nowhere to write"
private const val NoWatermark = "the watermark could not be read"

@ContributesBinding(AppScope::class)
@Inject
internal class FilmstripTapeExporter(
  private val filmstrip: Filmstrip,
  private val compositions: CompositionFactory,
  private val sources: VideoSourceResolver,
  private val watermarks: Watermarks,
) : TapeExporter {
  /** filmstrip queues a second export behind the first. The app refuses it, so one is never hidden. */
  private val running = Mutex()

  override fun export(
    video: VideoRef,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    watermark: Boolean,
    output: VideoRef,
  ): Flow<ExportProgress> =
    flow {
      if (!running.tryLock()) {
        emit(ExportProgress.Failed(MediaError.Busy))
        return@flow
      }
      try {
        val overlay = if (watermark) watermarks.overlay(video, look) else null
        if (watermark && overlay == null) {
          emit(ExportProgress.Failed(MediaError.Unknown(NoWatermark)))
          return@flow
        }
        write(video, output, exportSpec(quality.heightPx)) { compositions.create(it, look, text, overlay) }
      } finally {
        running.unlock()
      }
    }

  override fun copy(
    video: VideoRef,
    heightPx: Int,
    output: VideoRef,
  ): Flow<ExportProgress> =
    flow {
      running.withLock { write(video, output, exportSpec(heightPx, CopyKeyFrameInterval), compositions::plain) }
    }

  private suspend fun FlowCollector<ExportProgress>.write(
    video: VideoRef,
    output: VideoRef,
    spec: ExportSpec,
    composition: (MediaSource) -> Composition,
  ) {
    val source = sources.resolve(video)
    val sink = output.toMediaSink()
    if (source == null) {
      emit(ExportProgress.Failed(MediaError.Unreadable))
    } else if (sink == null) {
      emit(ExportProgress.Failed(MediaError.Unknown(UnwritableOutput)))
    } else {
      emitAll(filmstrip.export(composition(source), spec, sink).mapNotNull { it.toProgress() })
    }
  }

  override suspend fun estimate(
    video: VideoRef,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
  ): Long? {
    val source = sources.resolve(video) ?: return null
    val plan =
      when (val verdict = filmstrip.plan(compositions.create(source, look, text), exportSpec(quality.heightPx))) {
        is Verdict.Capable -> verdict.plan
        is Verdict.Degraded -> verdict.plan
        is Verdict.Incapable -> return null
      }
    return plan.estimate.outputSizeBytesMax
  }
}

/** Picture search on the 1080p copy lands on key frames, so closer key frames give it more pictures to show. */
private val CopyKeyFrameInterval = 500.milliseconds

private fun exportSpec(
  heightPx: Int,
  keyFrameInterval: Duration? = null,
): ExportSpec =
  ExportSpec(
    heightPx = heightPx,
    videoCodec = VideoCodec.H264,
    audioCodec = AudioCodec.Aac,
    hdr = HdrMode.ToneMapToSdr,
    keyFrameInterval = keyFrameInterval,
  )

private fun ExportStatus.toProgress(): ExportProgress? =
  when (this) {
    ExportStatus.Started -> {
      ExportProgress.Started
    }
    is ExportStatus.Progress -> {
      ExportProgress.Running(fraction, estimatedRemaining)
    }
    is ExportStatus.Success -> {
      output.toVideoRef()?.let(ExportProgress::Finished)
        ?: ExportProgress.Failed(MediaError.Unknown(UnnamedOutput))
    }
    is ExportStatus.Failure -> {
      ExportProgress.Failed(error.toMediaError())
    }
    else -> {
      null
    }
  }

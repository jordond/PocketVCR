package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.video.CopyFormat
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.TapeExporter
import dev.jordond.filmstrip.Filmstrip
import dev.jordond.filmstrip.codec.AudioCodec
import dev.jordond.filmstrip.codec.VideoCodec
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.export.ExportPlan
import dev.jordond.filmstrip.export.ExportSpec
import dev.jordond.filmstrip.export.ExportStatus
import dev.jordond.filmstrip.export.HdrMode
import dev.jordond.filmstrip.export.Verdict
import dev.jordond.filmstrip.media.FrameRate
import dev.jordond.filmstrip.media.MediaSource
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.sync.Mutex
import kotlin.time.Duration

private const val UnnamedOutput = "the export has no output file"
private const val UnwritableOutput = "the export has nowhere to write"

@ContributesBinding(AppScope::class)
@Inject
internal class FilmstripTapeExporter(
  private val filmstrip: Filmstrip,
  private val compositions: CompositionFactory,
  private val sources: VideoSourceResolver,
  private val layouts: ExportLayouts,
) : TapeExporter {
  // One piece of filmstrip work at a time: an export, or a copy for the deck.
  private val running = Mutex()

  // filmstrip queues a second export behind the first. The app refuses it, so one is never hidden.
  private val exporting = Mutex()

  override fun export(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    watermark: Boolean,
    leader: Boolean,
    output: VideoRef,
  ): Flow<ExportProgress> =
    flow {
      if (!exporting.tryLock()) {
        emit(ExportProgress.Failed(MediaError.Busy))
        return@flow
      }
      try {
        if (!running.tryLock()) {
          emit(ExportProgress.Waiting)
          running.lock()
        }
        try {
          write(parts, frame, from, look, quality, text, watermark, leader, output)
        } finally {
          running.unlock()
        }
      } finally {
        exporting.unlock()
      }
    }

  private suspend fun FlowCollector<ExportProgress>.write(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    watermark: Boolean,
    leader: Boolean,
    output: VideoRef,
  ) {
    val composition =
      when (val laid = layouts.compose(parts, frame, from, look, text, watermark, leader)) {
        is LayoutOutcome.Composed -> laid.composition
        is LayoutOutcome.Failed -> return emit(ExportProgress.Failed(laid.error))
      }
    val sink = output.toMediaSink()
    if (sink == null) {
      emit(ExportProgress.Failed(MediaError.Unknown(UnwritableOutput)))
    } else {
      emitAll(filmstrip.export(composition, exportSpec(quality.heightPx), sink).mapNotNull { it.toProgress() })
    }
  }

  override fun copy(
    video: VideoRef,
    heightPx: Int,
    output: VideoRef,
  ): Flow<ExportProgress> =
    flow {
      if (!running.tryLock()) {
        emit(ExportProgress.Waiting)
        running.lock()
      }
      try {
        writeCopy(video, output, copySpec(heightPx), compositions::plain)
      } finally {
        running.unlock()
      }
    }

  private suspend fun FlowCollector<ExportProgress>.writeCopy(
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
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    leader: Boolean,
  ): Long? = planned(parts, frame, from, look, quality, text, leader)?.estimate?.outputSizeBytesMax

  override suspend fun frameHeight(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
  ): Int? = layouts.frameHeight(parts, frame, from, look)

  override suspend fun wholeVideoShortSide(
    parts: List<PartToPlay>,
    from: ExportFrom,
  ): Int? = layouts.wholeVideoShortSide(parts, from)

  // On-screen text is drawn inside the frame and never changes its size.
  override suspend fun writtenHeight(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    quality: ExportQuality,
    leader: Boolean,
  ): Int? =
    planned(parts, frame, from, look, quality, OnScreenText.Off, leader)
      ?.output
      ?.size
      ?.height

  // A degraded plan is still the one the export follows: filmstrip clamps the frame and writes it.
  private suspend fun planned(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    leader: Boolean,
  ): ExportPlan? {
    val laid = layouts.compose(parts, frame, from, look, text, watermark = false, leader) as? LayoutOutcome.Composed
    return when (val verdict = filmstrip.plan(laid?.composition ?: return null, exportSpec(quality.heightPx))) {
      is Verdict.Capable -> verdict.plan
      is Verdict.Degraded -> verdict.plan
      is Verdict.Incapable -> null
    }
  }
}

// `ExportSpec` has no way to ask for 48 kHz or stereo, so the audio is the source's.
private fun copySpec(heightPx: Int): ExportSpec =
  exportSpec(heightPx, CopyFormat.KeyFrameInterval, frameRate = FrameRate.of(CopyFormat.FrameRate))

private fun exportSpec(
  heightPx: Int,
  keyFrameInterval: Duration? = null,
  frameRate: FrameRate? = null,
): ExportSpec =
  ExportSpec(
    heightPx = heightPx,
    videoCodec = VideoCodec.H264,
    audioCodec = AudioCodec.Aac,
    frameRate = frameRate,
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

package app.bekindrewind.core.platform.media.filmstrip

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.ExportProgress
import app.bekindrewind.core.platform.media.ExportQuality
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.OnScreenText
import app.bekindrewind.core.platform.media.TapeExporter
import dev.jordond.filmstrip.Filmstrip
import dev.jordond.filmstrip.codec.AudioCodec
import dev.jordond.filmstrip.codec.VideoCodec
import dev.jordond.filmstrip.export.ExportSpec
import dev.jordond.filmstrip.export.ExportStatus
import dev.jordond.filmstrip.export.HdrMode
import dev.jordond.filmstrip.export.Verdict
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.sync.Mutex

private const val UnnamedOutput = "the export has no output file"
private const val UnwritableOutput = "the export has nowhere to write"

@ContributesBinding(AppScope::class)
@Inject
internal class FilmstripTapeExporter(
  private val filmstrip: Filmstrip,
  private val compositions: CompositionFactory,
  private val sources: VideoSourceResolver,
) : TapeExporter {
  /** filmstrip queues a second export behind the first. The app refuses it, so one is never hidden. */
  private val running = Mutex()

  override fun export(
    video: VideoRef,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    output: VideoRef,
  ): Flow<ExportProgress> =
    flow {
      if (!running.tryLock()) {
        emit(ExportProgress.Failed(MediaError.Busy))
        return@flow
      }
      try {
        val source = sources.resolve(video)
        val sink = output.toMediaSink()
        if (source == null) {
          emit(ExportProgress.Failed(MediaError.Unreadable))
        } else if (sink == null) {
          emit(ExportProgress.Failed(MediaError.Unknown(UnwritableOutput)))
        } else {
          val statuses = filmstrip.export(compositions.create(source, look, text), quality.toSpec(), sink)
          emitAll(statuses.mapNotNull { it.toProgress() })
        }
      } finally {
        running.unlock()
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
      when (val verdict = filmstrip.plan(compositions.create(source, look, text), quality.toSpec())) {
        is Verdict.Capable -> verdict.plan
        is Verdict.Degraded -> verdict.plan
        is Verdict.Incapable -> return null
      }
    return plan.estimate.outputSizeBytesMax
  }
}

private fun ExportQuality.toSpec(): ExportSpec =
  ExportSpec(
    heightPx = heightPx,
    videoCodec = VideoCodec.H264,
    audioCodec = AudioCodec.Aac,
    hdr = HdrMode.ToneMapToSdr,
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

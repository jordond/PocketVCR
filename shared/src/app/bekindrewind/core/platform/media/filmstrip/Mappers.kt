package app.bekindrewind.core.platform.media.filmstrip

import app.bekindrewind.core.domain.look.PictureShape
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.MediaError
import dev.jordond.filmstrip.FilmstripError
import dev.jordond.filmstrip.effect.EffectSpec
import dev.jordond.filmstrip.effects.filters.crt.Crt
import dev.jordond.filmstrip.effects.filters.vhs.Tracking
import dev.jordond.filmstrip.effects.filters.vhs.Vhs
import dev.jordond.filmstrip.effects.geometry.Crop
import dev.jordond.filmstrip.geometry.AspectRatio
import dev.jordond.filmstrip.media.MediaSink
import dev.jordond.filmstrip.media.MediaSource
import dev.jordond.filmstrip.player.PlaybackError
import kotlin.math.abs
import dev.jordond.filmstrip.effects.filters.vhs.TapeSpeed as FilmstripTapeSpeed

private val TelevisionShape = AspectRatio(4, 3)
private const val MinBandHeight = 0.05f
private const val MaxBandHeight = 0.3f
private const val MinBandShift = 0.01f
private const val MaxBandShift = 0.08f
private const val MinBandSnow = 0.4f
private const val MaxBandSnow = 1f

/** Null for a video that has no location until the platform is asked for one. */
internal fun VideoRef.toMediaSource(): MediaSource? =
  when (this) {
    is VideoRef.File -> MediaSource.of(path)
    is VideoRef.Uri -> MediaSource.ofUri(uri)
    is VideoRef.Kept, is VideoRef.Asset -> null
  }

internal fun MediaSource.toVideoRef(): VideoRef? =
  when (this) {
    is MediaSource.Path -> VideoRef.File(path)
    is MediaSource.Uri -> VideoRef.Uri(uri)
    else -> null
  }

internal fun MediaSink.toVideoRef(): VideoRef? =
  when (this) {
    is MediaSink.Path -> VideoRef.File(path)
    is MediaSink.Uri -> VideoRef.Uri(uri)
    else -> null
  }

internal fun VhsLook.toEffects(): List<EffectSpec> =
  buildList {
    if (shape == PictureShape.FourByThree) add(Crop(TelevisionShape))
    add(Vhs(intensity = wear, tape = tapeSpeed.toFilmstrip(), seed = seed, tracking = tracking.toTracking()))
    if (tvGlass) add(Crt())
  }

/**
 * The tracking control has no direction in the picture: either side of centre rolls a band through
 * it, taller, more displaced and snowier the further the control is turned.
 */
private fun Float.toTracking(): Tracking {
  val error = abs(this)
  if (error == 0f) return Tracking.Off
  return Tracking.Rolling(
    height = lerp(MinBandHeight, MaxBandHeight, error),
    shift = lerp(MinBandShift, MaxBandShift, error),
    snow = lerp(MinBandSnow, MaxBandSnow, error),
  )
}

private fun lerp(
  start: Float,
  end: Float,
  fraction: Float,
): Float = start + (end - start) * fraction

private fun TapeSpeed.toFilmstrip(): FilmstripTapeSpeed =
  when (this) {
    TapeSpeed.SP -> FilmstripTapeSpeed.SP
    TapeSpeed.LP -> FilmstripTapeSpeed.LP
    TapeSpeed.EP -> FilmstripTapeSpeed.EP
  }

internal fun FilmstripError.toMediaError(): MediaError =
  when (this) {
    is FilmstripError.SourceUnreadable -> MediaError.Unreadable
    is FilmstripError.DecoderRejectedInput,
    is FilmstripError.SourceNotExportable,
    is FilmstripError.NoEncoder,
    is FilmstripError.UnsupportedResolution,
    -> MediaError.Unsupported
    is FilmstripError.InsufficientStorage -> MediaError.NoSpace
    is FilmstripError.InterruptedByBackgrounding -> MediaError.Interrupted
    else -> MediaError.Unknown(message)
  }

internal fun PlaybackError.toMediaError(): MediaError =
  when (this) {
    is PlaybackError.SourceUnreadable -> MediaError.Unreadable
    is PlaybackError.UnsupportedFormat,
    is PlaybackError.DecoderUnavailable,
    is PlaybackError.SourceNotExportable,
    -> MediaError.Unsupported
    else -> MediaError.Unknown(message)
  }

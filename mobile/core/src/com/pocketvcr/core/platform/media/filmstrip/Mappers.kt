package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.TapeSound
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.OnScreenText
import dev.jordond.filmstrip.FilmstripError
import dev.jordond.filmstrip.audio.AudioEffectSpec
import dev.jordond.filmstrip.effect.EffectSpec
import dev.jordond.filmstrip.effects.color.Brightness
import dev.jordond.filmstrip.effects.color.Contrast
import dev.jordond.filmstrip.effects.color.RgbAdjustment
import dev.jordond.filmstrip.effects.color.Saturation
import dev.jordond.filmstrip.effects.filters.camcorder.Camcorder
import dev.jordond.filmstrip.effects.filters.camcorder.ClockStyle
import dev.jordond.filmstrip.effects.filters.camcorder.DateStyle
import dev.jordond.filmstrip.effects.filters.camcorder.OsdCorner
import dev.jordond.filmstrip.effects.filters.camcorder.OsdElement
import dev.jordond.filmstrip.effects.filters.camcorder.RecordedAt
import dev.jordond.filmstrip.effects.filters.camcorder.TransportMode
import dev.jordond.filmstrip.effects.filters.crt.Crt
import dev.jordond.filmstrip.effects.filters.tape.TapeAudio
import dev.jordond.filmstrip.effects.filters.tape.Wobble
import dev.jordond.filmstrip.effects.filters.vhs.Tracking
import dev.jordond.filmstrip.effects.filters.vhs.Vhs
import dev.jordond.filmstrip.effects.geometry.Crop
import dev.jordond.filmstrip.effects.overlay.ImageOverlay
import dev.jordond.filmstrip.effects.spatial.Vignette
import dev.jordond.filmstrip.geometry.AspectRatio
import dev.jordond.filmstrip.media.MediaSink
import dev.jordond.filmstrip.media.MediaSource
import dev.jordond.filmstrip.player.PlaybackError
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import dev.jordond.filmstrip.effects.filters.vhs.TapeSpeed as FilmstripTapeSpeed

private const val MinBandHeight = 0.05f
private const val MaxBandHeight = 0.3f
private const val MinBandShift = 0.01f
private const val MaxBandShift = 0.08f
private const val MinBandSnow = 0.4f
private const val MaxBandSnow = 1f
private const val MinTapeSound = 0.7f
private const val MinHiss = 0.25f
private const val MaxHiss = 0.6f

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

/** Null for a video that has no location to write to. */
internal fun VideoRef.toMediaSink(): MediaSink? =
  when (this) {
    is VideoRef.File -> MediaSink.of(path)
    is VideoRef.Uri -> MediaSink.ofUri(uri)
    is VideoRef.Kept, is VideoRef.Asset -> null
  }

/**
 * The date stamp sits ahead of the tape effect so the tape degrades it. The format's own text sits
 * after it, clean, and a [watermark] is over everything.
 */
internal fun VhsLook.toEffects(
  text: OnScreenText = OnScreenText.Off,
  watermark: ImageOverlay? = null,
): List<EffectSpec> =
  buildList {
    shape.crop?.let { add(Crop(AspectRatio(it.width, it.height))) }
    if (text is OnScreenText.DateStamp) add(text.toDateStamp(format))
    addAll(picture())
    if (tvGlass) add(Crt())
    if (text == OnScreenText.PlayAndCounter) add(Camcorder(format.ownText()))
    if (watermark != null) add(watermark)
  }

/**
 * A format's picture: how much of the tape's wear shows, and a grade over it. They are built from
 * the effects filmstrip has, and none has been looked at on a device.
 */
private class FormatGrade(
  /** The share of the look's wear the tape effect is given. */
  val wear: Float,
  val grade: List<EffectSpec>,
)

private val BetamaxGrade =
  FormatGrade(
    wear = 0.55f,
    grade = listOf(RgbAdjustment(red = 0.95f, green = 1f, blue = 1.08f), Contrast(1.12f), Saturation(1.15f)),
  )
private val Hi8Grade =
  FormatGrade(
    wear = 0.45f,
    grade = listOf(Saturation(1.35f), Brightness(1.06f), RgbAdjustment(red = 1.06f, green = 1f, blue = 0.9f)),
  )
private val CctvGrade =
  FormatGrade(
    wear = 0.75f,
    grade = listOf(Saturation(0f), Contrast(1.5f), Brightness(0.92f), Vignette(strength = 0.45f)),
  )
private val BroadcastGrade = FormatGrade(wear = 0.2f, grade = listOf(Saturation(1.35f), Contrast(1.1f)))

private fun VhsLook.picture(): List<EffectSpec> {
  val tape = { share: Float ->
    Vhs(intensity = wear * share, tape = tapeSpeed.toFilmstrip(), seed = seed, tracking = tracking.toTracking())
  }
  val grade =
    when (format) {
      TapeFormat.Vhs -> return listOf(tape(1f))
      TapeFormat.Betamax -> BetamaxGrade
      TapeFormat.Hi8 -> Hi8Grade
      TapeFormat.Cctv -> CctvGrade
      TapeFormat.Broadcast -> BroadcastGrade
    }
  return grade.grade + tape(grade.wear)
}

private const val CameraLabel = "CAM 01"
private const val BetaLabel = "BETA"
private const val LiveLabel = "LIVE"
private const val ChannelLabel = "CH 03"

/** What a format writes on the picture in place of the deck's PLAY and counter. */
private fun TapeFormat.ownText(): List<OsdElement> =
  when (this) {
    TapeFormat.Vhs -> {
      listOf(OsdElement.Transport(TransportMode.Play), OsdElement.Counter())
    }
    TapeFormat.Betamax -> {
      listOf(OsdElement.Label(BetaLabel, OsdCorner.TopLeft), OsdElement.Counter())
    }
    TapeFormat.Hi8 -> {
      listOf(OsdElement.Rec(), OsdElement.Counter())
    }
    TapeFormat.Cctv -> {
      listOf(OsdElement.Label(CameraLabel, OsdCorner.TopLeft), OsdElement.Counter(withFrames = true))
    }
    TapeFormat.Broadcast -> {
      listOf(
        OsdElement.Label(LiveLabel, OsdCorner.TopLeft),
        OsdElement.Label(ChannelLabel, OsdCorner.TopRight),
      )
    }
  }

/** A security camera stamps the year first and counts the day in 24 hours. The rest stamp as a camcorder does. */
private fun OnScreenText.DateStamp.toDateStamp(
  format: TapeFormat,
  zone: TimeZone = TimeZone.currentSystemDefault(),
): Camcorder {
  val local = at.toLocalDateTime(zone)
  val elements =
    if (format == TapeFormat.Cctv) {
      listOf(OsdElement.Date(DateStyle.YearMonthDay), OsdElement.Clock(ClockStyle.TwentyFourHour))
    } else {
      listOf(OsdElement.Date(), OsdElement.Clock())
    }
  return Camcorder(
    elements = elements,
    recordedAt = RecordedAt(local.year, local.monthNumber, local.day, local.hour, local.minute, local.second),
  )
}

/** Mono takes intensity 1, because filmstrip folds the channels to one by intensity. */
internal fun VhsLook.toAudioEffects(): List<AudioEffectSpec> {
  val strength = lerp(MinTapeSound, 1f, wear)
  return listOf(
    TapeAudio(
      intensity = 1f,
      tape = tapeSpeed.toFilmstrip(),
      seed = seed,
      bandLimit = strength,
      hiss = lerp(MinHiss, MaxHiss, wear),
      wow = Wobble(depth = strength),
      flutter = Wobble(depth = strength),
      mono = sound == TapeSound.Mono,
    ),
  )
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

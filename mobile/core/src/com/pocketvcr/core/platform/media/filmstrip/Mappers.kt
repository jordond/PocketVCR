package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.export.OnScreenText
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.CropCentre
import com.pocketvcr.core.domain.tape.VideoRef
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
import dev.jordond.filmstrip.effects.geometry.CropRect
import dev.jordond.filmstrip.effects.geometry.Scale
import dev.jordond.filmstrip.effects.overlay.ImageOverlay
import dev.jordond.filmstrip.effects.spatial.Vignette
import dev.jordond.filmstrip.geometry.Anchor
import dev.jordond.filmstrip.geometry.AspectRatio
import dev.jordond.filmstrip.geometry.Fit
import dev.jordond.filmstrip.media.MediaSink
import dev.jordond.filmstrip.media.MediaSource
import dev.jordond.filmstrip.player.PlaybackError
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.time.Instant
import dev.jordond.filmstrip.effects.filters.vhs.TapeSpeed as FilmstripTapeSpeed

private const val MinBandHeight = 0.05f
private const val MaxBandHeight = 0.3f
private const val MinBandShift = 0.01f
private const val MaxBandShift = 0.08f
private const val MinBandSnow = 0.4f
private const val MaxBandSnow = 1f

/** How often a band crosses a well-tracked tape: the chance in each of filmstrip's four second windows, at full wear. */
private const val RestingBandChance = 0.15f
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
 * A video's shape, cut at clip scope and ahead of its date stamp so that the stamp is drawn on the
 * picture that is kept and not cut away with the rest. With the played file's [size], which only a
 * tape of parts that differ in size gives, the cut is a region of whole even pixels in the exact
 * ratio, centred, with no clip scaled. Without it the clip is cut by aspect, as a video alone is.
 *
 * The region is a workaround for filmstrip's ffmpeg backend: a clip-scope crop of clips that differ
 * in size reaches the join at sizes that do not match, which is refused as InvalidComposition. 0.4.0
 * did so through an odd size and a scale lowered ahead of the crop. 0.5.0's exact crop does not
 * lift it: cut by aspect, a 160x90 clip beside a 90x160 one under 4:3 reaches the join at 120x89
 * (`StampAndFrameRenderedTest`, measured 2026-11-17). 0.6.0 refuses the same pair (run 2026-11-20);
 * the fix is on filmstrip's main (`d80848dc9`) and not yet in a release. Once a release joins them,
 * every clip is cut by aspect. Delete then: `cutRegion` and `CutRegion` (with `toRect` and its
 * slack), `ShapeCut.Exact` and `cutUnits` in the domain, where `shapeCut` then only says whether a
 * tape is cut at all, the `how` of `Cutting` in `CompositionFactory`, the `size` argument of this
 * function and of `clipCut`, and the `CropRect` import here, and in the tests the cutRegion tests
 * of `FrameSizeTest`, `create_croppedShapeOnPartsOfDifferentSizes`,
 * `create_croppedShapeWithOnePartOfNoKnownSize`, `mixes(known = false)` and `tapeScopeCrop_...`.
 * `TapeLayoutTest`'s two `CropRect` assertions are re-expressed on the frame size. `PlayedSize` and
 * `PlayingPart.size` stay: they size the frame.
 */
internal fun VhsLook.clipShape(
  size: IntSize? = null,
  at: Float = CropCentre,
): List<EffectSpec> = clipCut(shape.crop, size, at)

/** [clipShape] to any [ratio]: the look's shape, or the screen's while ZOOM is on. */
internal fun clipCut(
  ratio: PictureRatio?,
  size: IntSize? = null,
  at: Float = CropCentre,
): List<EffectSpec> {
  if (ratio == null) return emptyList()
  // Only one way has anything left over, and filmstrip reads the anchor along that way alone.
  val cut =
    size?.let { cutRegion(it, ratio, at) }
      ?: return listOf(Crop(AspectRatio(ratio.width, ratio.height), anchor = Anchor(at, at)))
  return listOf(CropRect(cut.toRect(size)))
}

/**
 * What the tape does to every video, at composition scope: the fixed frame first, so that every
 * video sits in one frame of [frameSize], whichever video comes first, then the tape effect with its grade and glass.
 * The format's own text sits after them, clean, and a [watermark] is over everything. The
 * date stamp and the shape are per video, at clip scope (D191, [clipShape]). [crop] is what the
 * videos were cut to there: the look's shape, or the screen's ratio in its place while ZOOM is on.
 */
internal fun VhsLook.toEffects(
  text: OnScreenText = OnScreenText.Off,
  watermark: ImageOverlay? = null,
  frame: PictureRatio? = null,
  frameSize: IntSize? = null,
  crop: PictureRatio? = shape.crop,
): List<EffectSpec> =
  buildList {
    if (frame != null) {
      val fixed = frameSize?.let { PictureRatio(it.width, it.height) } ?: crop ?: frame
      add(Crop(AspectRatio(fixed.width, fixed.height), Fit.Contain))
      if (frameSize != null) add(Scale(frameSize.height))
    }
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

/**
 * A security camera stamps the year first and counts the day in 24 hours. The rest stamp as a
 * camcorder does. The stamp's clock starts at [origin] and runs on the composition's time.
 */
internal fun VhsLook.dateStamp(
  origin: Instant,
  zone: TimeZone = TimeZone.currentSystemDefault(),
): Camcorder {
  val local = origin.toLocalDateTime(zone)
  val elements =
    if (format == TapeFormat.Cctv) {
      listOf(OsdElement.Date(DateStyle.YearMonthDay), OsdElement.Clock(ClockStyle.TwentyFourHour))
    } else {
      listOf(OsdElement.Date(), OsdElement.Clock())
    }
  return Camcorder(
    elements = elements,
    recordedAt = RecordedAt(local.year, local.month.number, local.day, local.hour, local.minute, local.second),
  )
}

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
      mono = false,
    ),
  )
}

/**
 * The tracking control has no direction in the picture: either side of centre rolls a band through
 * it, taller, more displaced and snowier the further the control is turned. Centred, a band still
 * crosses now and then, as on a tape that tracks well, and rarer the less worn the tape is.
 */
private fun Float.toTracking(): Tracking {
  val error = abs(this)
  if (error == 0f) return Tracking.Events(chance = RestingBandChance)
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

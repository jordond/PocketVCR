package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.export.OwnText
import com.pocketvcr.core.model.export.OwnTitle
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.look.VhsLook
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
import dev.jordond.filmstrip.effects.geometry.Scale
import dev.jordond.filmstrip.effects.overlay.ImageOverlay
import dev.jordond.filmstrip.effects.spatial.Vignette
import dev.jordond.filmstrip.geometry.AspectRatio
import dev.jordond.filmstrip.geometry.Fit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import dev.jordond.filmstrip.effects.filters.vhs.TapeSpeed as FilmstripTapeSpeed

private const val MinBandHeight = 0.05f
private const val MaxBandHeight = 0.3f
private const val MinBandShift = 0.01f
private const val MaxBandShift = 0.08f
private const val MinBandSnow = 0.4f
private const val MaxBandSnow = 1f

// The chance of a band in each of filmstrip's four second windows, at full wear.
private const val RestingBandChance = 0.15f
private const val MinTapeSound = 0.7f
private const val MinHiss = 0.03f
private const val MaxHiss = 0.1f

/**
 * Lays the fixed frame first, so every video sits in one frame whichever comes first. The date stamp and
 * the shape are clip scope ([clipCut]), and [crop] is what they were cut to there: the look's shape, or
 * the ZOOM ratio. It only sizes the fixed frame here.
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

// Built from the effects filmstrip has. None has been looked at on a device.
private class FormatGrade(
  // Fraction of the look's wear passed to the tape effect.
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
    grade = listOf(Saturation(0f), Contrast(1.5f), Brightness(0.92f), Vignette(intensity = 0.45f)),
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

// Replaces the deck's PLAY and counter. Starts from the leader's label, so the two never disagree.
private fun TapeFormat.ownText(): List<OsdElement> =
  when (this) {
    TapeFormat.Vhs -> leaderText() + OsdElement.Counter()
    TapeFormat.Betamax -> leaderText() + OsdElement.Counter()
    TapeFormat.Hi8 -> leaderText() + OsdElement.Counter()
    TapeFormat.Cctv -> leaderText() + OsdElement.Counter(withFrames = true)
    TapeFormat.Broadcast -> listOf(OsdElement.Label(LiveLabel, OsdCorner.TopLeft)) + leaderText()
  }

/**
 * Gives the label a tape of this format shows before its picture. Broadcast leaves out LIVE, which belongs to a
 * programme, not to the bars before it.
 */
internal fun TapeFormat.leaderText(): List<OsdElement> =
  when (this) {
    TapeFormat.Vhs -> listOf(OsdElement.Transport(TransportMode.Play))
    TapeFormat.Betamax -> listOf(OsdElement.Label(BetaLabel, OsdCorner.TopLeft))
    TapeFormat.Hi8 -> listOf(OsdElement.Rec())
    TapeFormat.Cctv -> listOf(OsdElement.Label(CameraLabel, OsdCorner.TopLeft))
    TapeFormat.Broadcast -> listOf(OsdElement.Label(ChannelLabel, OsdCorner.TopRight))
  }

/**
 * A security camera stamps the year first with a 24-hour day, the rest as a camcorder does.
 */
internal fun VhsLook.dateStamp(
  origin: Instant,
  zone: TimeZone = TimeZone.currentSystemDefault(),
): Camcorder = Camcorder(elements = format.dateAndClock(), recordedAt = origin.toLocalDateTime(zone).recorded())

/**
 * Stamps a member's own title at the top left and their own date at the bottom left, fitting the title to a clip of
 * [clipAspect]. Sets the clock [back] by the time before the clip's composition starts the first video, so the
 * chosen moment is the first video's first frame. Null when there is nothing to draw. Never throws: a title the font
 * cannot draw is left out, since the error report would carry its text.
 */
internal fun VhsLook.ownStamp(
  text: OwnText,
  clipAspect: Float,
  back: Duration = Duration.ZERO,
): Camcorder? {
  val title =
    OwnTitle.fitted(text.title, clipAspect)?.let {
      runCatching { OsdElement.Label(it, OsdCorner.TopLeft) }.getOrNull()
    }
  val date = text.date
  val elements = listOfNotNull(title) + if (date != null) format.dateAndClock() else emptyList()
  if (elements.isEmpty()) return null
  if (date == null) return Camcorder(elements)
  // A LocalDateTime has no arithmetic of its own. Through UTC no time zone shifts the chosen time.
  val recordedAt = (date.toInstant(TimeZone.UTC) - back.inWholeSeconds.seconds).toLocalDateTime(TimeZone.UTC)
  return Camcorder(elements = elements, recordedAt = recordedAt.recorded())
}

private fun TapeFormat.dateAndClock(): List<OsdElement> =
  if (this == TapeFormat.Cctv) {
    listOf(OsdElement.Date(DateStyle.YearMonthDay), OsdElement.Clock(ClockStyle.TwentyFourHour))
  } else {
    listOf(OsdElement.Date(), OsdElement.Clock())
  }

private fun LocalDateTime.recorded(): RecordedAt {
  val clamped = coerceIn(MinRecorded, MaxRecorded)
  return RecordedAt(
    clamped.year,
    clamped.month.number,
    clamped.day,
    clamped.hour,
    clamped.minute,
    clamped.second,
  )
}

private val MinRecorded = LocalDateTime(1, 1, 1, 0, 0)
private val MaxRecorded = LocalDateTime(9999, 12, 31, 23, 59, 59)

internal fun VhsLook.toAudioEffects(): List<AudioEffectSpec> {
  val strength = lerp(MinTapeSound, 1f, wear)
  return listOf(
    TapeAudio(
      intensity = 1f,
      tape = tapeSpeed.toFilmstrip(),
      seed = seed,
      bandLimit = strength,
      hiss = if (tapeHiss) lerp(MinHiss, MaxHiss, wear) else 0f,
      wow = Wobble(depth = strength),
      flutter = Wobble(depth = strength),
      mono = false,
    ),
  )
}

// Either side of centre rolls a band. Centred, one still crosses now and then, rarer on a less worn tape.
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

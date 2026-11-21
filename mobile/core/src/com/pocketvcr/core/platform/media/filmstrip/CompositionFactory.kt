package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.export.OnScreenText
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.CropCentre
import com.pocketvcr.core.domain.tape.FrameGrid
import com.pocketvcr.core.domain.tape.ShapeCut
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.shapeCut
import com.pocketvcr.core.platform.media.ClipSpan
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.edit.CompositionBuilder
import dev.jordond.filmstrip.edit.compositionOf
import dev.jordond.filmstrip.effect.EffectSpec
import dev.jordond.filmstrip.effects.overlay.ImageOverlay
import dev.jordond.filmstrip.media.MediaSource
import dev.zacsweers.metro.Inject
import kotlin.jvm.JvmInline
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** The size in pixels of the file that is played, which is a copy's when a copy is played, never the original's. */
@JvmInline
internal value class PlayedSize(
  val pixels: IntSize,
)

/**
 * A part to play and the file to play it from, which the caller chose: the video itself, or its
 * copy. [size] is the played file's, when it is known: it sizes the tape's frame and the cut
 * of each clip, and is deliberately not [TapePart.displaySize], which is the original's.
 */
internal class PlayingPart(
  val part: TapePart,
  val source: MediaSource,
  val size: PlayedSize? = null,
)

/** What every clip of a tape is cut to, and how ([shapeCut]). */
private class Cutting(
  val ratio: PictureRatio?,
  val how: ShapeCut,
)

/** The one place a tape and its look become what filmstrip plays and exports. */
@Inject
internal class CompositionFactory {
  /**
   * Every part from its in point to its out point, back to back, under the tape's [look] in the
   * tape's [frame] (null leaves each video its own shape). From the second part on, its first
   * second is a clip of its own under the join's look, which adds no time, so the tape lasts the
   * parts' runtime and each part starts at its mark. [rollJoin] is false for reduced motion.
   *
   * [screenCrop] is the screen's ratio while ZOOM is on, which only playback gives: every video is
   * then cut to it, from the video itself and in place of the look's shape, so the two are never
   * nested. A copy and a preview of one never give it. A tape that cannot be cut to it
   * ([shapeCut]) is played as if it were not given.
   */
  fun create(
    parts: List<PlayingPart>,
    frame: PictureRatio?,
    look: VhsLook,
    text: OnScreenText = OnScreenText.Off,
    watermark: ImageOverlay? = null,
    rollJoin: Boolean = true,
    screenCrop: PictureRatio? = null,
  ): Composition {
    val sizes = parts.map { it.size?.pixels }
    val ratio = screenCrop?.takeIf { shapeCut(it, sizes) != ShapeCut.None } ?: look.shape.crop
    val frameSize = frame?.let { frameSizeOf(parts, it, ratio) }
    val cut = Cutting(ratio, shapeCut(ratio, sizes))
    return compositionOf {
      var start = Duration.ZERO
      parts.forEachIndexed { index, playing ->
        lay(playing, start, joined = index > 0, look, text, rollJoin, cut)
        start += playing.part.length
      }
      applyLook(look, frame, frameSize, text, watermark, ratio)
    }
  }

  /**
   * The size of the frame [create] gives these parts under [look] with no screen crop, which is a
   * copy's frame, or null when no part's size is known.
   */
  fun frameSize(
    parts: List<PlayingPart>,
    frame: PictureRatio,
    look: VhsLook,
  ): IntSize? = frameSizeOf(parts, frame, look.shape.crop)

  private fun frameSizeOf(
    parts: List<PlayingPart>,
    frame: PictureRatio,
    crop: PictureRatio?,
  ): IntSize? = frameSizeOf(crop ?: frame, parts.mapNotNull { it.size?.pixels }, cropped = crop != null)

  /**
   * One whole video as it plays on a tape of one, with nothing known of its file but where it is.
   * [part] is the video, whose own date a date stamp shows: the tape's date is fixed when the
   * tape is made, so it is another video's once that one has been taken off.
   */
  fun create(
    source: MediaSource,
    look: VhsLook,
    text: OnScreenText = OnScreenText.Off,
    watermark: ImageOverlay? = null,
    part: TapePart? = null,
  ): Composition =
    compositionOf {
      clip(
        source,
      ) {
        effects {
          addAll(
            clipEffects(
              look,
              text,
              part,
              start = Duration.ZERO,
              size = null,
              Cutting(look.shape.crop, ShapeCut.ByAspect),
            ),
          )
        }
      }
      applyLook(look, frame = null, frameSize = null, text, watermark, look.shape.crop)
    }

  /** One clip of [source] as it is, or [span] of it, with no look: what the trim screen shows. */
  fun clipOf(
    source: MediaSource,
    span: ClipSpan? = null,
  ): Composition =
    compositionOf {
      clip(source) { if (span != null) trim(span.from, span.to) }
    }

  /** The video as it is, for the copy the deck plays. */
  fun plain(source: MediaSource): Composition = compositionOf { clip(source) }

  private fun CompositionBuilder.applyLook(
    look: VhsLook,
    frame: PictureRatio?,
    frameSize: IntSize?,
    text: OnScreenText,
    watermark: ImageOverlay?,
    crop: PictureRatio?,
  ) {
    effects { addAll(look.toEffects(text, watermark, frame, frameSize, crop)) }
    audioEffects { addAll(look.toAudioEffects()) }
  }

  private fun CompositionBuilder.lay(
    playing: PlayingPart,
    start: Duration,
    joined: Boolean,
    look: VhsLook,
    text: OnScreenText,
    rollJoin: Boolean,
    cut: Cutting,
  ) {
    val part = playing.part
    val from = part.from ?: Duration.ZERO
    // A length measured in whole milliseconds can put the end a hair past the file's.
    val end = minOf(from + part.length, part.sourceLength)
    val headFrames = if (joined) Join.headFrames(FrameGrid.frameCount(part.length)) else 0
    val restFrom = from + Join.head(headFrames)
    if (headFrames > 0) {
      clip(playing.source) {
        trim(from, restFrom)
        fadeIn(Join.Dip)
        effects {
          addAll(clipEffects(look, text, part, start, playing.size?.pixels, cut))
          addAll(Join.look(headFrames, look.seed, rollJoin))
        }
      }
    }
    clip(playing.source) {
      trim(restFrom, end)
      effects { addAll(clipEffects(look, text, part, start, playing.size?.pixels, cut)) }
    }
  }

  /** The video's cut, taken from where the video has it ([TapePart.cropAt]), then its stamp on the picture that is kept. */
  private fun clipEffects(
    look: VhsLook,
    text: OnScreenText,
    part: TapePart?,
    start: Duration,
    size: IntSize?,
    cut: Cutting,
  ): List<EffectSpec> =
    when (cut.how) {
      ShapeCut.None -> emptyList()
      ShapeCut.ByAspect -> clipCut(cut.ratio, size = null, at = part?.cropAt ?: CropCentre)
      ShapeCut.Exact -> clipCut(cut.ratio, size, at = part?.cropAt ?: CropCentre)
    } +
      if (text is OnScreenText.DateStamp) listOf(look.dateStamp(origin(text, part, start))) else emptyList()

  /**
   * Where the stamp's clock starts. A clip-scope stamp runs on the composition's time, so the
   * clock is set back by the whole seconds the part starts into the tape, and the stamp then reads
   * the real time of each frame. The in point is added only when the date is the video's own.
   */
  private fun origin(
    text: OnScreenText.DateStamp,
    part: TapePart?,
    start: Duration,
  ): Instant {
    val into = (start + HalfSecond).inWholeSeconds.seconds
    val dated = part?.recordedAt?.plus(part.from ?: Duration.ZERO)
    return (dated ?: text.undated) - into
  }

  private companion object {
    val HalfSecond = 500.milliseconds
  }
}

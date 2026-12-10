@file:OptIn(ExperimentalFilmstripApi::class)

package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.export.OwnTitle
import com.pocketvcr.core.model.export.TapeLeader
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.CropCentre
import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.play.ShapeCut
import com.pocketvcr.core.model.tape.play.shapeCut
import com.pocketvcr.core.platform.media.ClipSpan
import dev.jordond.filmstrip.ExperimentalFilmstripApi
import dev.jordond.filmstrip.color.ArgbColor
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.edit.CompositionBuilder
import dev.jordond.filmstrip.edit.TrackContent
import dev.jordond.filmstrip.edit.compositionOf
import dev.jordond.filmstrip.effect.EffectSpec
import dev.jordond.filmstrip.effects.filters.camcorder.Camcorder
import dev.jordond.filmstrip.effects.overlay.ImageOverlay
import dev.jordond.filmstrip.effects.overlay.OverlayPosition
import dev.jordond.filmstrip.geometry.Anchor
import dev.jordond.filmstrip.media.ImageSource
import dev.jordond.filmstrip.media.MediaSource
import dev.zacsweers.metro.Inject
import kotlin.jvm.JvmInline
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Size of the played file. When a copy is played, this is the copy's size, never the original's.
 */
@JvmInline
internal value class PlayedSize(
  val pixels: IntSize,
)

/**
 * [size] is the played file's, never [TapePart.displaySize], which is the original's.
 */
internal class ResolvedPart(
  val part: TapePart,
  val source: MediaSource,
  val size: PlayedSize? = null,
) {
  /**
   * Gives the size the part is laid at: the played file's once it is turned. Every cut and the frame
   * are measured from it.
   */
  val shown: IntSize?
    get() = size?.pixels?.let(part.turn::of)
}

private class Cutting(
  val ratio: PictureRatio?,
  val how: ShapeCut,
)

@Inject
internal class CompositionFactory {
  /**
   * Lays every part from its in point to its out point under [look] in [frame], or each video in its own
   * shape when [frame] is null. From the second part on, its first second is a clip under the join's
   * look that adds no time, so each part starts at its mark. [rollJoin] is false for reduced motion.
   *
   * [screenCrop] is the ZOOM ratio, given only by playback. It replaces the look's shape, cut from the
   * video itself, so the two never nest. A tape [shapeCut] cannot cut to it plays without it.
   *
   * [leader] puts the format's tape leader, laid from its files, before the first part, which then rolls in as the
   * later parts do. Only a copy asks for it: the player never does.
   */
  fun create(
    parts: List<ResolvedPart>,
    frame: PictureRatio?,
    look: VhsLook,
    text: OnScreenText = OnScreenText.Off,
    watermark: ImageOverlay? = null,
    rollJoin: Boolean = true,
    screenCrop: PictureRatio? = null,
    leader: LeaderMedia? = null,
  ): Composition {
    val sizes = parts.map { it.shown }
    val zoomed = parts.any { it.part.zoomed }
    val ratio = screenCrop?.takeIf { shapeCut(it, sizes, zoomed) != ShapeCut.None } ?: look.shape.crop
    val frameSize = frame?.let { frameSizeOf(parts, it, ratio) }
    val cut = Cutting(ratio, shapeCut(ratio, sizes, zoomed))
    return compositionOf {
      if (leader != null) leader(look, text, leader)
      var start = if (leader != null) TapeLeader.Length else Duration.ZERO
      val back = if (leader != null) TapeLeader.Length else Duration.ZERO
      parts.forEachIndexed { index, playing ->
        lay(playing, start, joined = index > 0 || leader != null, look, text, rollJoin, cut, back)
        start += playing.part.length
      }
      applyLook(look, frame, frameSize, text, watermark, ratio)
    }
  }

  /**
   * A copy's frame. Null when no part's size is known.
   */
  fun frameSize(
    parts: List<ResolvedPart>,
    frame: PictureRatio,
    look: VhsLook,
  ): IntSize? = frameSizeOf(parts, frame, look.shape.crop)

  private fun frameSizeOf(
    parts: List<ResolvedPart>,
    frame: PictureRatio,
    crop: PictureRatio?,
  ): IntSize? = frameSizeOf(crop ?: frame, parts.mapNotNull { it.shown }, cropped = crop != null)

  /**
   * A date stamp shows [part]'s own date: the tape's is another video's once that one is taken off.
   *
   * With [leader], the leader comes first and [part], which it needs, rolls in after it as a tape's first part does.
   * Without it, the video is one clip as it always was.
   */
  fun create(
    source: MediaSource,
    look: VhsLook,
    text: OnScreenText = OnScreenText.Off,
    watermark: ImageOverlay? = null,
    part: TapePart? = null,
    leader: LeaderMedia? = null,
  ): Composition {
    require(leader == null || part != null) { "a leader needs the part it comes before" }
    return if (leader != null && part != null) {
      compositionOf {
        leader(look, text, leader)
        val cut = Cutting(look.shape.crop, ShapeCut.ByAspect)
        lay(
          ResolvedPart(part, source),
          TapeLeader.Length,
          joined = true,
          look,
          text,
          rollJoin = true,
          cut,
          TapeLeader.Length,
        )
        applyLook(look, frame = null, frameSize = null, text, watermark, look.shape.crop)
      }
    } else {
      whole(source, look, text, watermark, part)
    }
  }

  private fun whole(
    source: MediaSource,
    look: VhsLook,
    text: OnScreenText,
    watermark: ImageOverlay?,
    part: TapePart?,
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
              back = Duration.ZERO,
            ),
          )
        }
      }
      applyLook(look, frame = null, frameSize = null, text, watermark, look.shape.crop)
    }

  fun clipOf(
    source: MediaSource,
    span: ClipSpan? = null,
    turn: PictureTurn = PictureTurn.None,
  ): Composition =
    compositionOf {
      clip(source) {
        if (span != null) trim(span.from, span.to)
        effects { addAll(turn.toEffects()) }
      }
    }

  fun plain(source: MediaSource): Composition = compositionOf { clip(source) }

  /**
   * Lays [look]'s leader with none of a part's effects: no shape cut, zoom or date stamp. The bars are centred at the
   * frame's width, and the frame cuts off what is past its top and bottom. The format's label is part of the
   * recording, drawn over the bars, unless [text] already draws it over the whole copy. The grade and the tape run
   * over it all, as the look is laid at composition scope. A deck's clunk plays from the start on a track of its own,
   * mixed under the tape's sound, and is shorter than the leader, so it never sets the copy's length.
   *
   * The leader ends on [TapeLeader.SnowLength] of its colour with no label or bars, under full snow that clears.
   */
  private fun CompositionBuilder.leader(
    look: VhsLook,
    text: OnScreenText,
    media: LeaderMedia,
  ) {
    val leader = TapeLeader.of(look.format)
    solid(ArgbColor(leader.color), TapeLeader.Length - TapeLeader.SnowLength) {
      effects {
        if (leader.bars) {
          val bars = requireNotNull(media.bars) { "a leader with bars needs their picture" }
          add(ImageOverlay(ImageSource.ofBytes(bars), OverlayPosition.Centered(Anchor.Center), scale = 1f))
        }
        if (text != OnScreenText.PlayAndCounter) add(Camcorder(look.format.leaderText(), aboveOverlays = true))
      }
    }
    // No bars under the snow: an overlay draws over the tape look of its scope, so it would hide the snow.
    solid(ArgbColor(leader.color), TapeLeader.SnowLength) {
      effects { add(Join.snow(look.seed)) }
    }
    if (leader.clunk) {
      val clunk = requireNotNull(media.clunk) { "a leader with a clunk needs its sound" }
      // No hint: filmstrip names the bytes .wav from their RIFF header.
      track(TrackContent.Audio) {
        start(Duration.ZERO)
        clip(MediaSource.ofBytes(clunk))
      }
    }
  }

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
    playing: ResolvedPart,
    start: Duration,
    joined: Boolean,
    look: VhsLook,
    text: OnScreenText,
    rollJoin: Boolean,
    cut: Cutting,
    back: Duration,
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
          addAll(clipEffects(look, text, part, start, playing.shown, cut, back))
          addAll(Join.look(headFrames, look.seed, rollJoin))
        }
      }
    }
    clip(playing.source) {
      trim(restFrom, end)
      effects { addAll(clipEffects(look, text, part, start, playing.shown, cut, back)) }
    }
  }

  private fun clipEffects(
    look: VhsLook,
    text: OnScreenText,
    part: TapePart?,
    start: Duration,
    size: IntSize?,
    cut: Cutting,
    back: Duration,
  ): List<EffectSpec> =
    part?.turn?.toEffects().orEmpty() +
      (zoomed(part, size, cut) ?: shaped(part, size, cut)) +
      when (text) {
        is OnScreenText.DateStamp -> listOf(look.dateStamp(origin(text, part, start)))
        is OnScreenText.Own -> listOfNotNull(look.ownStamp(text.text, clipAspect(part, size, cut), back))
        OnScreenText.Off, OnScreenText.PlayAndCounter -> emptyList()
      }

  /**
   * Gives the clip's width over its height after its cut, which is what a clip-scope stamp lays its text out in: the
   * cut's ratio where one is cut, and the video's own shape where none is. A video of no known size counts as a
   * portrait one, the narrowest there is.
   */
  private fun clipAspect(
    part: TapePart?,
    size: IntSize?,
    cut: Cutting,
  ): Float {
    val ratio = cut.ratio
    if (ratio != null && cut.how != ShapeCut.None) return ratio.aspect
    val shown = size ?: part?.pictureSize ?: return OwnTitle.narrowest(emptyList(), crop = null)
    return shown.width.toFloat() / shown.height
  }

  private fun shaped(
    part: TapePart?,
    size: IntSize?,
    cut: Cutting,
  ): List<EffectSpec> =
    when (cut.how) {
      ShapeCut.None -> emptyList()
      ShapeCut.ByAspect -> clipCut(cut.ratio, size = null, at = part?.cropAt ?: CropCentre)
      ShapeCut.Exact -> clipCut(cut.ratio, size, at = part?.cropAt ?: CropCentre)
    }

  /**
   * Cuts a zoomed part closer: to the shape its neighbours are cut to, or to its own where none is cut.
   * Null for a part not zoomed, one of no known size and one too small, which are cut as [shaped] cuts.
   */
  private fun zoomed(
    part: TapePart?,
    size: IntSize?,
    cut: Cutting,
  ): List<EffectSpec>? {
    if (part == null || !part.zoomed || size == null) return null
    return zoomCut(cut.ratio.takeIf { cut.how != ShapeCut.None }, size, part.zoom, part.cropAt, part.cropAcross)
  }

  /**
   * Sets the stamp's clock back by the whole seconds the part starts into the tape, since a clip-scope
   * stamp runs on the composition's time. Adds the in point only when the date is the video's own.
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

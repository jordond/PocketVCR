package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.export.OnScreenText
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.PlayedFile
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.motion.ReducedMotion
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.effects.overlay.ImageOverlay
import dev.jordond.filmstrip.media.MediaSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private const val ProbesAtOnce = 4

/** The size of a picture read from a source that is already resolved, for when the video's own probe fails. */
internal fun interface SourceSizer {
  suspend fun sizeOf(source: MediaSource): IntSize?
}

/**
 * The parts the player has loaded, each with the one source it resolved, so that a new look does
 * not resolve them again. Either every part is held or none is.
 */
internal class TapeLayout(
  private val compositions: CompositionFactory,
  private val sources: VideoSourceResolver,
  private val prober: VideoProber,
  private val sizer: SourceSizer,
  private val reducedMotion: ReducedMotion,
) {
  private var parts: List<PlayingPart> = emptyList()
  private var frame: PictureRatio? = null
  private var look: VhsLook? = null

  /** The screen's ratio while ZOOM is on. It is the television's, so it outlasts a tape: [load] and [clear] leave it. */
  private var screenCrop: PictureRatio? = null

  /**
   * Resolves [tapeParts] in order and stops at the first that cannot be reached, leaving nothing
   * held. Each part is sized by the file that is played, which is the [PlayedFile] it came with:
   * the stored [com.pocketvcr.core.domain.tape.TapePart.displaySize] stands for the played size
   * only when the original is played. For a copy the size is the one given, or else a probe of
   * the copy, and never the original's. A size that cannot be read is left unknown.
   */
  suspend fun load(
    tapeParts: List<PartToPlay>,
    tapeFrame: PictureRatio,
  ): MediaError? {
    parts = emptyList()
    frame = null
    if (tapeParts.isEmpty()) return MediaError.Unreadable
    val files = tapeParts.map { item -> sources.resolve(item.part.video) ?: return MediaError.Unreadable }
    val sizes = sizesOf(tapeParts, files)
    parts = tapeParts.mapIndexed { index, item -> PlayingPart(item.part, files[index], sizes[index]) }
    frame = tapeFrame
    return null
  }

  /** Null when nothing is loaded. The join rolls unless the person has asked for less motion. */
  fun compose(look: VhsLook): Composition? {
    this.look = look
    return if (parts.isEmpty()) {
      null
    } else {
      compositions.create(
        parts,
        frame,
        look,
        rollJoin = !reducedMotion.enabled.value,
        screenCrop = screenCrop,
      )
    }
  }

  /**
   * Moves the crop of each held part named in [crops] and lays the tape again under the look it
   * last had. Null when nothing is loaded, no look was given yet, or no held part moved.
   */
  fun slide(crops: Map<PartId, Float>): Composition? {
    val slid =
      parts.map { playing ->
        val at = crops[playing.part.id]?.coerceIn(0f, 1f)
        if (at == null || at == playing.part.cropAt) {
          playing
        } else {
          PlayingPart(playing.part.copy(cropAt = at), playing.source, playing.size)
        }
      }
    if (slid == parts) return null
    parts = slid
    return look?.let(::compose)
  }

  /**
   * Crops what is played to the screen's [ratio], or to nothing when it is null, and lays the tape
   * again under the look it last had. Null when the ratio is the one held, nothing is loaded or no
   * look was given yet; the ratio is kept all the same, for the tape that is loaded next.
   */
  fun setScreenCrop(ratio: PictureRatio?): Composition? {
    if (ratio == screenCrop) return null
    screenCrop = ratio
    return look?.let(::compose)
  }

  /**
   * What an export or a preview of the loaded parts lays: [compose] with [text] and a [watermark],
   * and the join always whole (`rollJoin`), as a copy has it whatever the person's motion setting
   * says, so it does not read [reducedMotion]. It is never cut to the screen: ZOOM is not a copy's.
   */
  fun composeForExport(
    look: VhsLook,
    text: OnScreenText,
    watermark: ImageOverlay?,
  ): Composition? =
    frame?.takeIf { parts.isNotEmpty() }?.let {
      compositions.create(parts, it, look, text, watermark, rollJoin = true)
    }

  /** The height of the frame [composeForExport] gives, or null when nothing is loaded or no size is known. */
  fun frameHeight(look: VhsLook): Int? =
    frame?.takeIf { parts.isNotEmpty() }?.let { compositions.frameSize(parts, it, look)?.height }

  fun clear() {
    parts = emptyList()
    frame = null
    look = null
  }

  private suspend fun sizesOf(
    tapeParts: List<PartToPlay>,
    files: List<MediaSource>,
  ): List<PlayedSize?> =
    coroutineScope {
      val permits = Semaphore(ProbesAtOnce)
      tapeParts
        .mapIndexed { index, item ->
          async {
            val known =
              when (val file = item.file) {
                PlayedFile.Original -> item.part.displaySize
                is PlayedFile.Copy -> file.size
              }
            (known ?: permits.withPermit { probeSize(item, files[index]) })?.let(::PlayedSize)
          }
        }.awaitAll()
    }

  /** The video's probe, and when that gives nothing, the already resolved source read once more. */
  private suspend fun probeSize(
    item: PartToPlay,
    source: MediaSource,
  ): IntSize? =
    attempt { (prober.probe(item.part.video) as? ProbeOutcome.Playable)?.info?.displaySize }
      ?: attempt { sizer.sizeOf(source) }

  private suspend fun attempt(read: suspend () -> IntSize?): IntSize? =
    try {
      read()
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      null
    }
}

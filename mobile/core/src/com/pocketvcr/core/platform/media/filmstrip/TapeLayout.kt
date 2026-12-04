package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.play.PlayedFile
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.infoOrNull
import com.pocketvcr.core.platform.motion.ReducedMotion
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.effects.overlay.ImageOverlay
import dev.jordond.filmstrip.media.MediaSource
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private const val ProbesAtOnce = 4
private val Log = Logger.withTag("TapeLayout")

/**
 * Reads the size of an already resolved source, for when the video's own probe fails.
 */
internal fun interface SourceSizer {
  suspend fun sizeOf(source: MediaSource): IntSize?
}

/**
 * Holds every part or none, each with its resolved source, so a new look does not resolve them again.
 */
internal class TapeLayout(
  private val compositions: CompositionFactory,
  private val sources: VideoSourceResolver,
  private val prober: VideoProber,
  private val sizer: SourceSizer,
  private val reducedMotion: ReducedMotion,
) {
  private var parts: List<ResolvedPart> = emptyList()
  private var frame: PictureRatio? = null
  private var look: VhsLook? = null

  // Belongs to the television, so it outlasts a tape: [load] and [clear] leave it.
  private var screenCrop: PictureRatio? = null

  /**
   * Resolves [tapeParts] in order and stops at the first that cannot be reached, holding nothing. Sizes
   * each part by its played file: `TapePart.displaySize` only when the original plays, and for a copy the
   * given size or a probe of the copy. A size that cannot be read stays unknown.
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
    parts = tapeParts.mapIndexed { index, item -> ResolvedPart(item.part, files[index], sizes[index]) }
    frame = tapeFrame
    return null
  }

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
   * Null when nothing is loaded, no look was given yet, or no held part moved.
   */
  fun slide(crops: Map<PartId, Float>): Composition? {
    val slid =
      parts.map { playing ->
        val at = crops[playing.part.id]?.coerceIn(0f, 1f)
        if (at == null || at == playing.part.cropAt) {
          playing
        } else {
          ResolvedPart(playing.part.copy(cropAt = at), playing.source, playing.size)
        }
      }
    if (slid == parts) return null
    parts = slid
    return look?.let(::compose)
  }

  /**
   * Null when the ratio is unchanged, nothing is loaded or no look was given yet. The ratio is kept regardless.
   */
  fun setScreenCrop(ratio: PictureRatio?): Composition? {
    if (ratio == screenCrop) return null
    screenCrop = ratio
    return look?.let(::compose)
  }

  /**
   * The join always rolls whole, whatever [reducedMotion] says, and ZOOM never applies.
   */
  fun composeForExport(
    look: VhsLook,
    text: OnScreenText,
    watermark: ImageOverlay?,
    leader: LeaderMedia?,
  ): Composition? =
    frame?.takeIf { parts.isNotEmpty() }?.let {
      compositions.create(parts, it, look, text, watermark, rollJoin = true, leader = leader)
    }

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

  private suspend fun probeSize(
    item: PartToPlay,
    source: MediaSource,
  ): IntSize? =
    nullOnFailure(Log, "Could not probe the size of ${item.part.id.value}", Severity.Debug) {
      prober.infoOrNull(item.part.video)?.displaySize
    } ?: nullOnFailure(Log, "Could not read the size of ${item.part.id.value}", Severity.Debug) { sizer.sizeOf(source) }
}

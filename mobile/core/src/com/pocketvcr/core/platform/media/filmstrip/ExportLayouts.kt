package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.infoOrNull
import com.pocketvcr.core.platform.motion.NoReducedMotion
import dev.jordond.filmstrip.Filmstrip
import dev.jordond.filmstrip.edit.Composition
import dev.zacsweers.metro.Inject

private const val NoWatermark = "the watermark could not be read"
private const val NoLeader = "the leader's files could not be read"

internal sealed interface LayoutOutcome {
  data class Composed(
    val composition: Composition,
  ) : LayoutOutcome

  data class Failed(
    val error: MediaError,
  ) : LayoutOutcome
}

/**
 * A tape of one whole video is laid as one source with no tape frame, anything else as the player lays it.
 */
@Inject
internal class ExportLayouts(
  private val compositions: CompositionFactory,
  private val sources: VideoSourceResolver,
  private val prober: VideoProber,
  private val filmstrip: Filmstrip,
  private val watermarks: WatermarkOverlays,
  private val leaderBars: LeaderBars,
) {
  private fun layout(): TapeLayout =
    TapeLayout(compositions, sources, prober, FilmstripSourceSizer(filmstrip), NoReducedMotion)

  // The caller says whether the video is copied from its original: never guessed from the list. A zoomed video is
  // laid as a tape of one is, which reads the size its cut is measured from.
  private fun List<PartToPlay>.wholeVideo(from: ExportFrom): PartToPlay? =
    if (from ==
      ExportFrom.Originals
    ) {
      single().takeIf { !it.part.zoomed }
    } else {
      null
    }

  suspend fun compose(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    text: OnScreenText,
    watermark: Boolean,
    leader: Boolean,
  ): LayoutOutcome {
    val media =
      if (leader) {
        leaderBars.mediaFor(
          look,
        ) ?: return LayoutOutcome.Failed(MediaError.Unknown(NoLeader))
      } else {
        null
      }
    val whole = parts.wholeVideo(from)
    if (whole != null) {
      val video = whole.part.video
      val source = sources.resolve(video) ?: return LayoutOutcome.Failed(MediaError.Unreadable)
      val overlay = if (watermark) watermarks.overlay(video, look, whole.part.turn) else null
      if (watermark && overlay == null) return LayoutOutcome.Failed(MediaError.Unknown(NoWatermark))
      return LayoutOutcome.Composed(compositions.create(source, look, text, overlay, whole.part, media))
    }
    val layout = layout()
    layout.load(parts, frame)?.let { return LayoutOutcome.Failed(it) }
    val overlay = if (watermark) watermarks.overlay(frame, look) else null
    if (watermark && overlay == null) return LayoutOutcome.Failed(MediaError.Unknown(NoWatermark))
    val composition =
      layout.composeForExport(look, text, overlay, media) ?: return LayoutOutcome.Failed(MediaError.Unreadable)
    return LayoutOutcome.Composed(composition)
  }

  /**
   * Gives the height one whole video keeps once it is cut to [look]'s shape, with no cap, and a tape's frame height
   * for anything else.
   */
  suspend fun frameHeight(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
  ): Int? {
    val whole = parts.wholeVideo(from)
    if (whole != null) return whole.shown()?.let { cutHeight(it, look.shape.crop) }
    val layout = layout()
    if (layout.load(parts, frame) != null) return null
    return layout.frameHeight(look)
  }

  /**
   * Gives the shorter side of the one whole video a copy is made from. Null for a tape laid in a frame, whose copies
   * are capped, and for a video of no known size.
   */
  suspend fun wholeVideoShortSide(
    parts: List<PartToPlay>,
    from: ExportFrom,
  ): Int? = parts.wholeVideo(from)?.shown()?.let { minOf(it.width, it.height) }

  private suspend fun PartToPlay.shown(): IntSize? = prober.infoOrNull(part.video)?.displaySize?.let(part.turn::of)
}

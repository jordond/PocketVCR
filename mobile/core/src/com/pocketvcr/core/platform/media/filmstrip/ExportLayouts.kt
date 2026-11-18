package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.domain.export.PartSource
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.OnScreenText
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.motion.NoReducedMotion
import dev.jordond.filmstrip.Filmstrip
import dev.jordond.filmstrip.edit.Composition
import dev.zacsweers.metro.Inject

private const val NoWatermark = "the watermark could not be read"

internal sealed interface Laid {
  data class Composed(
    val composition: Composition,
  ) : Laid

  data class Failed(
    val error: MediaError,
  ) : Laid
}

/**
 * Lays a tape's parts for an export, an estimate or a preview: the one place that says how. A tape
 * of one whole video as itself is laid as it always was, one source with no frame of the tape's
 *, and anything else as the player lays its parts, in the tape's frame. The join in
 * the second is always whole, since the layout composes it with its roll on.
 */
@Inject
internal class ExportLayouts(
  private val compositions: CompositionFactory,
  private val sources: VideoSourceResolver,
  private val prober: VideoProber,
  private val filmstrip: Filmstrip,
  private val watermarks: Watermarks,
) {
  private fun layout(): TapeLayout =
    TapeLayout(compositions, sources, prober, { filmstrip.probe(it).displaySize() }, NoReducedMotion)

  /** The one video of a tape of one whole video, which the caller says is copied from its original: never guessed from the list. */
  private fun List<PartToPlay>.wholeVideo(from: PartSource): PartToPlay? =
    if (from ==
      PartSource.Originals
    ) {
      single()
    } else {
      null
    }

  suspend fun compose(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: PartSource,
    look: VhsLook,
    text: OnScreenText,
    watermark: Boolean,
  ): Laid {
    val whole = parts.wholeVideo(from)
    if (whole != null) {
      val video = whole.part.video
      val source = sources.resolve(video) ?: return Laid.Failed(MediaError.Unreadable)
      val overlay = if (watermark) watermarks.overlay(video, look) else null
      if (watermark && overlay == null) return Laid.Failed(MediaError.Unknown(NoWatermark))
      return Laid.Composed(compositions.create(source, look, text, overlay, whole.part))
    }
    val layout = layout()
    layout.load(parts, frame)?.let { return Laid.Failed(it) }
    val overlay = if (watermark) watermarks.overlay(frame, look) else null
    if (watermark && overlay == null) return Laid.Failed(MediaError.Unknown(NoWatermark))
    val composition = layout.composeForExport(look, text, overlay) ?: return Laid.Failed(MediaError.Unreadable)
    return Laid.Composed(composition)
  }

  /** The height of the picture the copy has, or null when it cannot be told. */
  suspend fun frameHeight(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: PartSource,
    look: VhsLook,
  ): Int? {
    val whole = parts.wholeVideo(from)
    if (whole != null) {
      return (prober.probe(whole.part.video) as? ProbeOutcome.Playable)?.info?.displaySize?.height
    }
    val layout = layout()
    if (layout.load(parts, frame) != null) return null
    return layout.frameHeight(look)
  }
}

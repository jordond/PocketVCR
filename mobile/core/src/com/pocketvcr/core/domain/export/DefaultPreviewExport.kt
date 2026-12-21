package com.pocketvcr.core.domain.export

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.play.TapeAvailability
import com.pocketvcr.core.model.export.ExportPreview
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.platform.media.ExportPreviewer
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import com.pocketvcr.core.platform.media.VideoThumbnail
import com.pocketvcr.core.platform.media.VideoThumbnailer
import com.pocketvcr.core.platform.media.pictures.labelMoment
import com.pocketvcr.core.platform.media.pictures.tapeLabelMoment
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow

/**
 * The preview is small on every screen, so it is rendered at the height of a label picture's slot.
 */
internal const val PreviewHeightPx = 360

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultPreviewExport(
  private val inputs: ExportInputs,
  private val previewer: ExportPreviewer,
  private val thumbnailer: VideoThumbnailer,
  private val availability: TapeAvailability,
) : PreviewExport {
  override fun previews(
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    texts: List<OnScreenText>,
    watermark: Boolean,
  ): Flow<ExportPreview> =
    flow {
      val part = included.firstOrNull() ?: return@flow
      val from = availability.exportFrom(tape)
      val laid = inputs.found(included, from)
      var plain = false
      texts.forEach { text ->
        val outcome =
          previewer.frame(laid, tape.frame, from, look, text, watermark, part.tapeLabelMoment, PreviewHeightPx)
        if (outcome is ThumbnailOutcome.Made) {
          hand(outcome.thumbnail) { ExportPreview.Framed(text, it.image, it::close) }
        } else if (!plain) {
          val thumbnail = thumbnailer.thumbnail(part.video, part.labelMoment, PreviewHeightPx, part.turn)
          if (thumbnail is ThumbnailOutcome.Made) {
            plain = true
            hand(thumbnail.thumbnail) { ExportPreview.Plain(it.image, it::close) }
          }
        }
      }
    }

  /**
   * Gives [thumbnail] to the collector, or closes it when the collection was cancelled before it could. Once the
   * collector has it, it is the collector's, even if the collector then stops the flow.
   */
  private suspend fun FlowCollector<ExportPreview>.hand(
    thumbnail: VideoThumbnail,
    preview: (VideoThumbnail) -> ExportPreview,
  ) {
    try {
      currentCoroutineContext().ensureActive()
    } catch (cancelled: CancellationException) {
      thumbnail.close()
      throw cancelled
    }
    emit(preview(thumbnail))
  }

  override suspend fun load(
    player: TapePlayer,
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    text: OnScreenText,
    watermark: Boolean,
    leader: Boolean,
  ): MediaError? {
    if (included.isEmpty()) return MediaError.Unreadable
    val from = availability.exportFrom(tape)
    return player.loadCopy(inputs.found(included, from), tape.frame, from, look, text, watermark, leader)
  }
}

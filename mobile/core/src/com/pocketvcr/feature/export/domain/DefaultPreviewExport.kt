package com.pocketvcr.feature.export.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.export.ExportPreview
import com.pocketvcr.core.domain.export.ExportSources
import com.pocketvcr.core.domain.export.OnScreenText
import com.pocketvcr.core.domain.export.PreviewExport
import com.pocketvcr.core.domain.export.exportSource
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.platform.media.ExportPreviewer
import com.pocketvcr.core.platform.media.Thumbnail
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import com.pocketvcr.core.platform.media.VideoThumbnailer
import com.pocketvcr.core.platform.media.labelMoment
import com.pocketvcr.core.platform.media.tapeLabelMoment
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** The preview is small on every screen, so it is rendered at the height of a label picture's slot. */
internal const val PreviewHeightPx = 360

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultPreviewExport(
  private val sources: ExportSources,
  private val previewer: ExportPreviewer,
  private val thumbnailer: VideoThumbnailer,
) : PreviewExport {
  override fun previews(
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    texts: List<OnScreenText>,
    watermark: Boolean,
  ): Flow<ExportPreview> =
    flow {
      val made = mutableListOf<Thumbnail>()
      try {
        val part = included.firstOrNull()
        if (part != null) {
          val laid = sources.found(included, tape.exportSource())
          var plain = false
          texts.forEach { text ->
            val outcome =
              previewer.frame(
                laid,
                tape.frame,
                tape.exportSource(),
                look,
                text,
                watermark,
                part.tapeLabelMoment,
                PreviewHeightPx,
              )
            if (outcome is ThumbnailOutcome.Made) {
              made += outcome.thumbnail
              emit(ExportPreview.Framed(text, outcome.thumbnail.image))
            } else if (!plain) {
              val thumbnail = thumbnailer.thumbnail(part.video, part.labelMoment, PreviewHeightPx)
              if (thumbnail is ThumbnailOutcome.Made) {
                plain = true
                made += thumbnail.thumbnail
                emit(ExportPreview.Plain(thumbnail.thumbnail.image))
              }
            }
          }
        }
        awaitCancellation()
      } finally {
        made.forEach(Thumbnail::close)
      }
    }
}

package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.media.ExportPreviewer
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.OnScreenText
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import dev.jordond.filmstrip.still.FrameRenderer
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.time.Duration

@ContributesBinding(AppScope::class)
@Inject
internal class FilmstripExportPreviewer(
  private val frames: FrameRenderer,
  private val compositions: CompositionFactory,
  private val sources: VideoSourceResolver,
) : ExportPreviewer {
  override suspend fun frame(
    video: VideoRef,
    look: VhsLook,
    text: OnScreenText,
    at: Duration,
    heightPx: Int,
  ): ThumbnailOutcome {
    val source = sources.resolve(video) ?: return ThumbnailOutcome.Failed(MediaError.Unreadable)
    return frames.frame(compositions.create(source, look, text), at, heightPx).toThumbnailOutcome()
  }
}

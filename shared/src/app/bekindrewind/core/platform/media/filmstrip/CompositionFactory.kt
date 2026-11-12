package app.bekindrewind.core.platform.media.filmstrip

import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.edit.compositionOf
import dev.zacsweers.metro.Inject

/** The one place a video and its look become what filmstrip plays and exports. */
@Inject
internal class CompositionFactory {
  fun create(
    video: VideoRef,
    look: VhsLook,
  ): Composition =
    compositionOf {
      clip(video.toMediaSource())
      effects { addAll(look.toEffects()) }
    }
}

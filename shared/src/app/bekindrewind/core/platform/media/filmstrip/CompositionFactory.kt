package app.bekindrewind.core.platform.media.filmstrip

import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.platform.media.OnScreenText
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.edit.compositionOf
import dev.jordond.filmstrip.media.MediaSource
import dev.zacsweers.metro.Inject

/** The one place a video and its look become what filmstrip plays and exports. */
@Inject
internal class CompositionFactory {
  fun create(
    source: MediaSource,
    look: VhsLook,
    text: OnScreenText = OnScreenText.Off,
  ): Composition =
    compositionOf {
      clip(source)
      effects { addAll(look.toEffects(text)) }
      audioEffects { addAll(look.toAudioEffects()) }
    }

  /** The video as it is, for the copy the deck plays. */
  fun plain(source: MediaSource): Composition = compositionOf { clip(source) }
}

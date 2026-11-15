package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.platform.media.OnScreenText
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.edit.compositionOf
import dev.jordond.filmstrip.effects.overlay.ImageOverlay
import dev.jordond.filmstrip.media.MediaSource
import dev.zacsweers.metro.Inject

/** The one place a video and its look become what filmstrip plays and exports. */
@Inject
internal class CompositionFactory {
  fun create(
    source: MediaSource,
    look: VhsLook,
    text: OnScreenText = OnScreenText.Off,
    watermark: ImageOverlay? = null,
  ): Composition =
    compositionOf {
      clip(source)
      effects { addAll(look.toEffects(text, watermark)) }
      audioEffects { addAll(look.toAudioEffects()) }
    }

  /** The video as it is, for the copy the deck plays. */
  fun plain(source: MediaSource): Composition = compositionOf { clip(source) }
}

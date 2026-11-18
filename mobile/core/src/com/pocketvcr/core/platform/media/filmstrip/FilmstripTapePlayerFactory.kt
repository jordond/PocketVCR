package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.motion.ReducedMotion
import dev.jordond.filmstrip.Filmstrip
import dev.jordond.filmstrip.media.MediaSource
import dev.jordond.filmstrip.player.PreviewFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope

@ContributesBinding(AppScope::class)
@Inject
internal class FilmstripTapePlayerFactory(
  private val previews: PreviewFactory,
  private val compositions: CompositionFactory,
  private val sources: VideoSourceResolver,
  private val prober: VideoProber,
  private val filmstrip: Filmstrip,
  private val reducedMotion: ReducedMotion,
) : TapePlayerFactory {
  override fun create(scope: CoroutineScope): TapePlayer =
    FilmstripTapePlayer(previews, compositions, sources, prober, { sizeOf(it) }, reducedMotion, filmstrip, scope)

  private suspend fun sizeOf(source: MediaSource): IntSize? = filmstrip.probe(source).displaySize()
}

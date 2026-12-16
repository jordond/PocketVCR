package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.platform.app.AppForeground
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.motion.ReducedMotion
import dev.jordond.filmstrip.Filmstrip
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
  private val exports: ExportLayouts,
  private val foreground: AppForeground,
) : TapePlayerFactory {
  override fun create(scope: CoroutineScope): TapePlayer =
    FilmstripTapePlayer(
      previews,
      compositions,
      sources,
      prober,
      FilmstripSourceSizer(filmstrip),
      reducedMotion,
      filmstrip,
      exports,
      foreground,
      scope,
    )
}

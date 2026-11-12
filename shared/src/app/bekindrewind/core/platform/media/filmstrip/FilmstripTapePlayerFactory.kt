package app.bekindrewind.core.platform.media.filmstrip

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.platform.media.TapePlayer
import app.bekindrewind.core.platform.media.TapePlayerFactory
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
) : TapePlayerFactory {
  override fun create(scope: CoroutineScope): TapePlayer = FilmstripTapePlayer(previews, compositions, sources, scope)
}

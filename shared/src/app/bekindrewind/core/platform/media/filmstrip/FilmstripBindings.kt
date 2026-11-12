package app.bekindrewind.core.platform.media.filmstrip

import app.bekindrewind.core.di.AppScope
import dev.jordond.filmstrip.Filmstrip
import dev.jordond.filmstrip.allBackends
import dev.jordond.filmstrip.effects.filters.filters
import dev.jordond.filmstrip.player.PreviewFactory
import dev.jordond.filmstrip.still.FrameRenderer
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@BindingContainer
@ContributesTo(AppScope::class)
internal object FilmstripBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideFilmstrip(): Filmstrip =
    Filmstrip {
      allBackends()
      filters()
    }

  @Provides
  fun providePreviewFactory(filmstrip: Filmstrip): PreviewFactory = filmstrip

  @Provides
  fun provideFrameRenderer(filmstrip: Filmstrip): FrameRenderer = filmstrip
}

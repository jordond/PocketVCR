package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.platform.crash.FailureDetails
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
  fun provideFilmstrip(failures: FailureDetails): Filmstrip =
    Filmstrip {
      allBackends()
      filters()
      addDiagnosticListener { event -> failures.record(event) }
    }

  @Provides
  fun providePreviewFactory(filmstrip: Filmstrip): PreviewFactory = filmstrip

  @Provides
  fun provideFrameRenderer(filmstrip: Filmstrip): FrameRenderer = filmstrip
}

package app.bekindrewind.di

import app.bekindrewind.core.domain.deck.DeckSession
import app.bekindrewind.core.domain.deck.DeckSessionFactory
import app.bekindrewind.core.platform.media.TapeExporter
import app.bekindrewind.core.platform.media.TapePlayer
import app.bekindrewind.core.platform.media.VideoProber
import app.bekindrewind.core.platform.media.VideoThumbnailer
import app.bekindrewind.core.platform.media.filmstrip.CompositionFactory
import app.bekindrewind.core.platform.media.filmstrip.FilmstripTapeExporter
import app.bekindrewind.core.platform.media.filmstrip.FilmstripTapePlayer
import app.bekindrewind.core.platform.media.filmstrip.FilmstripVideoProber
import app.bekindrewind.core.platform.media.filmstrip.FilmstripVideoThumbnailer
import app.bekindrewind.feature.deck.domain.DefaultDeck
import dev.jordond.filmstrip.Filmstrip
import dev.jordond.filmstrip.allBackends
import dev.jordond.filmstrip.effects.filters.filters
import kotlinx.coroutines.CoroutineScope
import kotlin.time.TimeSource

/**
 * The composition root, written by hand until the Metro spike (roadmap 0.4) has run. Everything
 * it hands out is an interface, so replacing it with a generated graph changes no consumer.
 */
class AppGraph {
  private val filmstrip: Filmstrip by lazy {
    Filmstrip {
      allBackends()
      filters()
    }
  }
  private val compositions = CompositionFactory()

  val videoProber: VideoProber by lazy { FilmstripVideoProber(filmstrip) }
  val videoThumbnailer: VideoThumbnailer by lazy { FilmstripVideoThumbnailer(filmstrip) }
  val tapeExporter: TapeExporter by lazy { FilmstripTapeExporter(filmstrip, compositions) }

  val deckSessions: DeckSessionFactory =
    DeckSessionFactory { scope ->
      val player = tapePlayer(scope)
      DeckSession(DefaultDeck(player, scope, TimeSource.Monotonic), player)
    }

  private fun tapePlayer(scope: CoroutineScope): TapePlayer = FilmstripTapePlayer(filmstrip, compositions, scope)
}

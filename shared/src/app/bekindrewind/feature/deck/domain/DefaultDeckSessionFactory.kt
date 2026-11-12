package app.bekindrewind.feature.deck.domain

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.deck.DeckSession
import app.bekindrewind.core.domain.deck.DeckSessionFactory
import app.bekindrewind.core.domain.deck.DeckSettings
import app.bekindrewind.core.platform.media.TapePlayerFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlin.time.TimeSource

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultDeckSessionFactory(
  private val players: TapePlayerFactory,
  private val timeSource: TimeSource.WithComparableMarks,
  private val settings: () -> DeckSettings,
) : DeckSessionFactory {
  override fun open(scope: CoroutineScope): DeckSession {
    val player = players.create(scope)
    return DeckSession(DefaultDeck(player, scope, timeSource, settings = settings), player)
  }
}

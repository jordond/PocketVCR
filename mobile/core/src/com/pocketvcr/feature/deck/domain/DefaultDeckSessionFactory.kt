package com.pocketvcr.feature.deck.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.deck.DeckSession
import com.pocketvcr.core.domain.deck.DeckSessionFactory
import com.pocketvcr.core.domain.deck.DeckSettings
import com.pocketvcr.core.platform.media.TapePlayerFactory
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

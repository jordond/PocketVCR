package com.pocketvcr.core.domain.config

import com.pocketvcr.core.data.config.RemoteConfigRepository
import com.pocketvcr.core.data.config.StoreDisplayRepository
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.config.DisplayFacts
import com.pocketvcr.core.model.config.DisplayReading
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlin.time.Clock

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultReadDisplay(
  private val remoteConfig: RemoteConfigRepository,
  private val storeDisplay: StoreDisplayRepository,
  private val membership: MembershipRepository,
  private val clock: Clock,
) : ReadDisplay {
  override fun invoke(again: Flow<Unit>): Flow<DisplayReading?> =
    combine(
      remoteConfig.config,
      storeDisplay.state,
      membership.readStanding,
      membership.knownPrices,
      again,
    ) { config, kept, standing, prices, _ ->
      if (config == null || kept == null || standing == null) return@combine null
      val facts = DisplayFacts(membership.storeOpen, standing, membership.stocked, clock.now(), kept.dismissed, prices)
      DisplayReading(config.store, facts, kept.seen)
    }
}

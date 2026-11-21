package com.pocketvcr.feature.config.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.DisplayFacts
import com.pocketvcr.core.domain.config.DisplayReading
import com.pocketvcr.core.domain.config.ReadDisplay
import com.pocketvcr.core.domain.config.RemoteConfigRepository
import com.pocketvcr.core.domain.config.StoreDisplayRepository
import com.pocketvcr.core.domain.membership.MembershipRepository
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
  override fun invoke(again: Flow<Any?>): Flow<DisplayReading?> =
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

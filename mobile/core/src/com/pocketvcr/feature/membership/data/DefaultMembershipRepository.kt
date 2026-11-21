package com.pocketvcr.feature.membership.data

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.RestoreOutcome
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StandingOverride
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.store.AppUserId
import com.pocketvcr.core.domain.store.EntitlementId
import com.pocketvcr.core.domain.store.Entitlements
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PurchaseResult
import com.pocketvcr.core.domain.store.RestoreResult
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.platform.billing.Billing
import com.pocketvcr.core.platform.store.StoreFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

private const val StoreName = "membership"

internal val MembershipEntitlement = EntitlementId("membership")

/** The card's entitlement was named before the packs. Every other one has its product's name. */
internal val StoreItem.entitlement: EntitlementId
  get() = if (this == StoreItem.Card) MembershipEntitlement else EntitlementId(product.value)

private val MemberItems: List<StoreItem> = listOf(StoreItem.Card, StoreItem.OwnTheStore)

private fun Entitlements.items(): Set<StoreItem> = StoreItem.all.filterTo(mutableSetOf()) { it.entitlement in this }

/**
 * The standing as one stored value. The store's answer is not kept by the billing library for a
 * one-time purchase when the device is offline, so what was bought stays bought from this copy,
 * and the copy follows the store whenever the store does answer, which is also how a refund is
 * noticed.
 *
 * An order on hold is remembered here too, because the store only ever says that the customer
 * does not have the item yet, which is also what it says of an order that was declined. So a hold
 * ends when the item arrives, or when the customer restores and the store does not have it for
 * them.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultMembershipRepository(
  private val billing: Billing,
  stores: StoreFactory,
  scope: CoroutineScope,
  private val clock: Clock,
  private val zone: () -> TimeZone,
  override: StandingOverride,
) : MembershipRepository {
  private val store = stores.create(StoreName, Standing.serializer(), Standing())

  /** Calls to [buy] and [restore] that have not answered, each of which says its own result. */
  private val asking = MutableStateFlow(0)
  private val arrived = MutableSharedFlow<StoreItem>(extraBufferCapacity = StoreItem.all.size)

  override val storeOpen: Boolean get() = billing.available

  override val appUserId: AppUserId? get() = billing.appUserId

  override val stocked: Set<Pack> = Pack.entries.filterTo(mutableSetOf()) { it.available }

  private val stored = combine(store.data, override.standing) { stored, forced -> forced ?: stored }

  override val standing: StateFlow<Standing> = stored.stateIn(scope, SharingStarted.Eagerly, Standing())

  override suspend fun storedStanding(): Standing = stored.first()

  override val readStanding: Flow<Standing?> = stored.stateIn(scope, SharingStarted.Eagerly, null)

  override val arrivals: Flow<StoreItem> = arrived.asSharedFlow()

  private val known = MutableStateFlow<StorePrices?>(null)

  override val knownPrices: StateFlow<StorePrices?> = known.asStateFlow()

  init {
    scope.launch { billing.entitlements.filterNotNull().collect { follow(it, endsHolds = false) } }
    // Asked once at launch, so the store and the pickers open with their prices in place.
    if (storeOpen) scope.launch { prices() }
  }

  override suspend fun prices(): StorePrices? {
    val products = billing.products(StoreItem.all.map { it.product }) ?: return known.value
    val priceOf = products.associate { it.id to it.price }
    return StorePrices(
      StoreItem.all.mapNotNull { item -> priceOf[item.product]?.let { item to it } }.toMap(),
    ).also { known.value = it }
  }

  override suspend fun buy(item: StoreItem): PurchaseResult {
    asking.update { it + 1 }
    try {
      val result = billing.purchase(item.product)
      when (result) {
        PurchaseResult.Purchased -> {
          store.update { it.holding(it.items + item, billing.entitlements.value).copy(holds = it.holds - item) }
        }
        PurchaseResult.Pending -> {
          store.update { it.copy(holds = it.holds + item) }
        }
        PurchaseResult.Cancelled, is PurchaseResult.Failed -> {}
      }
      return result
    } finally {
      asking.update { it - 1 }
    }
  }

  override suspend fun restore(): RestoreOutcome {
    asking.update { it + 1 }
    try {
      return when (val result = billing.restore()) {
        is RestoreResult.Failed -> {
          RestoreOutcome.Failed(result.failure)
        }
        is RestoreResult.Restored -> {
          follow(result.entitlements, endsHolds = true)
          val items = result.entitlements.items()
          if (items.isEmpty()) RestoreOutcome.NothingToRestore else RestoreOutcome.Restored(items)
        }
      }
    } finally {
      asking.update { it - 1 }
    }
  }

  private suspend fun follow(
    entitlements: Entitlements,
    endsHolds: Boolean,
  ) {
    val held = entitlements.items()
    var cameThrough = emptySet<StoreItem>()
    store.update { stored ->
      cameThrough = stored.holds intersect held
      val next = stored.holding(held, entitlements)
      next.copy(holds = if (endsHolds) emptySet() else stored.holds - held).takeUnless { it == stored } ?: stored
    }
    if (asking.value == 0 && !endsHolds) cameThrough.forEach(arrived::tryEmit)
  }

  /**
   * This standing with exactly [items] owned. The store's date wins over one this device made up
   * while the store was silent, and a date once given is kept when membership ends.
   */
  private fun Standing.holding(
    items: Set<StoreItem>,
    entitlements: Entitlements?,
  ): Standing {
    val ownsTheStore = StoreItem.OwnTheStore in items
    val isMember = StoreItem.Card in items || ownsTheStore
    val purchasedAt = MemberItems.mapNotNull { entitlements?.purchasedAt?.get(it.entitlement) }.minOrNull()
    return copy(
      hasCard = StoreItem.Card in items,
      memberSince = if (isMember) purchasedAt?.toDate() ?: memberSince ?: clock.now().toDate() else memberSince,
      ownership =
        Ownership(
          packs = items.filterIsInstance<StoreItem.OfPack>().mapTo(mutableSetOf()) { it.pack },
          ownsTheStore = ownsTheStore,
          bundles = items.filterIsInstance<StoreItem.Bundle>().mapTo(mutableSetOf()) { it.kind },
        ),
    )
  }

  private fun Instant.toDate(): LocalDate = toLocalDateTime(zone()).date
}

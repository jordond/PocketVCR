package com.pocketvcr.core.data.membership

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.membership.RestoreOutcome
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.AppUserId
import com.pocketvcr.core.model.store.BillingPurchaseOutcome
import com.pocketvcr.core.model.store.EntitlementId
import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.StorePrices
import com.pocketvcr.core.platform.billing.Billing
import com.pocketvcr.core.platform.billing.BillingRestoreOutcome
import com.pocketvcr.core.platform.billing.Entitlements
import com.pocketvcr.core.platform.storage.PersistedFactory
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
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.time.Clock
import kotlin.time.Instant

private const val FileName = "membership"

internal val MembershipEntitlement = EntitlementId("membership")

// The card's entitlement is `membership`, and every other item's is its product's name.
internal val StoreItem.entitlement: EntitlementId
  get() = if (this == StoreItem.Card) MembershipEntitlement else EntitlementId(product.value)

private val MemberItems: List<StoreItem> = listOf(StoreItem.Card, StoreItem.OwnTheStore)

private fun Entitlements.items(): Set<StoreItem> = StoreItem.all.filterTo(mutableSetOf()) { it.entitlement in this }

/**
 * Stores the standing as one value. The billing library does not keep the store's answer for a
 * one-time purchase while the device is offline, so what was bought stays bought from this copy, and
 * the copy follows the store whenever the store does answer, which is also how a refund is noticed.
 *
 * An order on hold is remembered here too, because the store only ever says that the customer does
 * not have the item yet, which is also what it says of a declined order. So a hold ends when the item
 * arrives, or when the customer restores and the store does not have it for them.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultMembershipRepository(
  private val billing: Billing,
  persisted: PersistedFactory,
  private val scope: CoroutineScope,
  private val clock: Clock,
  private val zone: () -> TimeZone,
  override: StandingOverride,
) : MembershipRepository {
  private val store = persisted.create(FileName, Standing.serializer(), Standing())

  // A buy or restore that has not answered says its own result, so no arrival is sent meanwhile.
  private val unanswered = MutableStateFlow(0)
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

  @OptIn(ExperimentalAtomicApi::class)
  private val started = AtomicBoolean(false)

  @OptIn(ExperimentalAtomicApi::class)
  override fun start() {
    if (!started.compareAndSet(expectedValue = false, newValue = true)) return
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

  override suspend fun buy(item: StoreItem): BillingPurchaseOutcome {
    unanswered.update { it + 1 }
    try {
      val result = billing.purchase(item.product)
      when (result) {
        BillingPurchaseOutcome.Purchased -> {
          store.update { it.holding(it.items + item, billing.entitlements.value).copy(holds = it.holds - item) }
        }
        BillingPurchaseOutcome.Pending -> {
          store.update { it.copy(holds = it.holds + item) }
        }
        BillingPurchaseOutcome.Cancelled, is BillingPurchaseOutcome.Failed -> {}
      }
      return result
    } finally {
      unanswered.update { it - 1 }
    }
  }

  override suspend fun restore(): RestoreOutcome {
    unanswered.update { it + 1 }
    try {
      return when (val result = billing.restore()) {
        is BillingRestoreOutcome.Failed -> {
          RestoreOutcome.Failed(result.failure)
        }
        is BillingRestoreOutcome.Restored -> {
          follow(result.entitlements, endsHolds = true)
          val items = result.entitlements.items()
          if (items.isEmpty()) RestoreOutcome.NothingToRestore else RestoreOutcome.Restored(items)
        }
      }
    } finally {
      unanswered.update { it - 1 }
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
    if (unanswered.value == 0 && !endsHolds) cameThrough.forEach(arrived::tryEmit)
  }

  // The store's date wins over one this device made up while the store was silent, and a date once given
  // is kept when membership ends.
  private fun Standing.holding(
    items: Set<StoreItem>,
    entitlements: Entitlements?,
  ): Standing {
    val next = copy(hasCard = StoreItem.Card in items, ownership = Ownership.of(items))
    if (!next.isMember) return next
    val purchasedAt = MemberItems.mapNotNull { entitlements?.purchasedAt?.get(it.entitlement) }.minOrNull()
    return next.copy(memberSince = purchasedAt?.toDate() ?: memberSince ?: clock.now().toDate())
  }

  private fun Instant.toDate(): LocalDate = toLocalDateTime(zone()).date
}

package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.app.AppPlatform
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.store.StoreFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

/** Which RevenueCat store a development build sells from. */
enum class BillingStore {
  /** The RevenueCat project's Test Store: products that exist only in the dashboard, and no money. */
  Test,

  /** Google Play or the App Store, which a release build always sells from. */
  Platform,
}

/**
 * A development build's choice of [BillingStore], kept across launches. It is read once, when the
 * app starts, because RevenueCat is configured once per process, so a change applies on the next
 * launch. A release build always sells from the platform's store.
 */
interface BillingStoreChoice {
  /** False in a release build, and where nothing can be bought (desktop and web). */
  val available: Boolean

  /** The choice, [BillingStore.Test] while none was made. */
  val store: Flow<BillingStore>

  /** Kept for the next launch. Ignored where not [available]. */
  suspend fun choose(store: BillingStore)
}

private const val StoreName = "billing_store"

private val Selling = setOf(AppPlatform.Android, AppPlatform.Ios)

@Serializable
internal data class StoredBillingStore(
  val store: BillingStore = BillingStore.Test,
)

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class StoredBillingStoreChoice(
  appInfo: AppInfo,
  stores: StoreFactory,
) : BillingStoreChoice {
  private val kept = stores.create(StoreName, StoredBillingStore.serializer(), StoredBillingStore())

  override val available: Boolean = appInfo.isDebugBuild && appInfo.platform in Selling

  override val store: Flow<BillingStore> = kept.data.map { it.store }

  override suspend fun choose(store: BillingStore) {
    if (!available) return
    kept.update { StoredBillingStore(store) }
  }
}

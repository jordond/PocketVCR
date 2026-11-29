package com.pocketvcr.core.platform.billing

import co.touchlab.kermit.Logger
import com.pocketvcr.core.model.store.AppUserId
import com.pocketvcr.core.model.store.BillingFailure
import com.pocketvcr.core.model.store.BillingPurchaseOutcome
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.EntitlementId
import com.pocketvcr.core.model.store.ProductId
import com.pocketvcr.core.platform.app.BuildConfig
import com.revenuecat.purchases.kmp.Purchases
import com.revenuecat.purchases.kmp.PurchasesDelegate
import com.revenuecat.purchases.kmp.configure
import com.revenuecat.purchases.kmp.models.CustomerInfo
import com.revenuecat.purchases.kmp.models.PurchasesError
import com.revenuecat.purchases.kmp.models.PurchasesErrorCode
import com.revenuecat.purchases.kmp.models.StoreProduct
import com.revenuecat.purchases.kmp.models.StoreTransaction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.jvm.JvmInline
import kotlin.time.Instant

private val Log = Logger.withTag("RevenueCatBilling")

@JvmInline
internal value class RevenueCatApiKey(
  val value: String,
) {
  companion object {
    /**
     * Gives null for a blank key, which a build given none has.
     */
    fun of(text: String): RevenueCatApiKey? = text.trim().takeIf { it.isNotEmpty() }?.let(::RevenueCatApiKey)
  }
}

/**
 * Sells products that exist only in the RevenueCat dashboard. The SDK ends a release build configured
 * with it on purpose, so only debug builds read it, as their default.
 */
private val TestStoreApiKey: RevenueCatApiKey? = RevenueCatApiKey.of(BuildConfig.RevenueCatTest)

/**
 * A development build reads [choice] once, before RevenueCat is configured.
 */
internal fun revenueCatBilling(
  storeApiKey: RevenueCatApiKey?,
  choice: BillingEnvironmentChoice,
  scope: CoroutineScope,
  main: CoroutineDispatcher,
  isDebugBuild: Boolean,
): Billing =
  when {
    !isDebugBuild -> {
      storeApiKey?.let(::RevenueCatBilling) ?: NoBilling
    }
    storeApiKey == null && TestStoreApiKey == null -> {
      NoBilling
    }
    else -> {
      DeferredBilling(scope) {
        val key = revenueCatApiKey(storeApiKey, TestStoreApiKey, isDebugBuild, choice.environment.first())
        // Configured on the main thread, as the SDK registers for the app's lifecycle there.
        withContext(main) { key?.let(::RevenueCatBilling) ?: NoBilling }
      }
    }
  }

/**
 * A development build falls back to the other store's key when the chosen one has none.
 */
internal fun revenueCatApiKey(
  storeApiKey: RevenueCatApiKey?,
  testStoreApiKey: RevenueCatApiKey?,
  isDebugBuild: Boolean,
  chosen: BillingEnvironment = BillingEnvironment.Test,
): RevenueCatApiKey? =
  when {
    !isDebugBuild -> storeApiKey
    chosen == BillingEnvironment.Test -> testStoreApiKey ?: storeApiKey
    else -> storeApiKey ?: testStoreApiKey
  }

/**
 * A cancelled call stops waiting, but the store goes on and a late purchase or restore still reaches [entitlements].
 */
internal class RevenueCatBilling(
  apiKey: RevenueCatApiKey,
) : Billing {
  private val active = MutableStateFlow<Entitlements?>(null)

  // Written from the SDK's callbacks and read from the caller's coroutine.
  private val storeProducts = MutableStateFlow(emptyMap<ProductId, StoreProduct>())

  private val purchases: Purchases =
    Purchases.configure(apiKey = apiKey.value).also { purchases ->
      purchases.delegate =
        object : PurchasesDelegate {
          override fun onCustomerInfoUpdated(customerInfo: CustomerInfo) = accept(customerInfo)

          override fun onPurchasePromoProduct(
            product: StoreProduct,
            startPurchase: (
              onError: (error: PurchasesError, userCancelled: Boolean) -> Unit,
              onSuccess: (storeTransaction: StoreTransaction, customerInfo: CustomerInfo) -> Unit,
            ) -> Unit,
          ) = Unit
        }
      purchases.getCustomerInfo(
        onError = { Log.w { "No customer info at start: $it" } },
        onSuccess = ::accept,
      )
    }

  override val available: Boolean = true

  override val appUserId: AppUserId get() = AppUserId(purchases.appUserID)

  override val entitlements: StateFlow<Entitlements?> = active.asStateFlow()

  override suspend fun products(ids: List<ProductId>): List<PricedProduct>? =
    storeProducts(ids)?.map { PricedProduct(ProductId(it.id), DisplayPrice(it.price.formatted)) }

  override suspend fun purchase(id: ProductId): BillingPurchaseOutcome {
    val product =
      storeProducts.value[id]
        ?: (storeProducts(listOf(id)) ?: return BillingPurchaseOutcome.Failed(BillingFailure.Network)).firstOrNull()
        ?: return BillingPurchaseOutcome.Failed(BillingFailure.Unavailable)
    return suspendCancellableCoroutine { continuation ->
      purchases.purchase(
        storeProduct = product,
        onError = { error, userCancelled ->
          Log.w { "Purchase of ${id.value} did not complete: $error" }
          continuation.resume(billingPurchaseOutcome(error.code, userCancelled))
        },
        onSuccess = { _, customerInfo ->
          accept(customerInfo)
          continuation.resume(BillingPurchaseOutcome.Purchased)
        },
      )
    }
  }

  override suspend fun restore(): BillingRestoreOutcome =
    suspendCancellableCoroutine { continuation ->
      purchases.restorePurchases(
        onError = { error ->
          Log.w { "Restore failed: $error" }
          continuation.resume(BillingRestoreOutcome.Failed(billingFailure(error.code)))
        },
        onSuccess = { customerInfo ->
          accept(customerInfo)
          continuation.resume(BillingRestoreOutcome.Restored(customerInfo.activeEntitlements()))
        },
      )
    }

  private suspend fun storeProducts(ids: List<ProductId>): List<StoreProduct>? =
    suspendCancellableCoroutine { continuation ->
      purchases.getProducts(
        productIds = ids.map(ProductId::value),
        onError = { error ->
          Log.w { "Products did not load: $error" }
          continuation.resume(null)
        },
        onSuccess = { found ->
          storeProducts.update { known -> known + found.associateBy { ProductId(it.id) } }
          continuation.resume(found)
        },
      )
    }

  private fun accept(customerInfo: CustomerInfo) {
    active.value = customerInfo.activeEntitlements()
  }
}

private fun CustomerInfo.activeEntitlements(): Entitlements =
  Entitlements(
    entitlements.active.entries.associate { (id, info) ->
      EntitlementId(id) to info.originalPurchaseDateMillis?.let(Instant::fromEpochMilliseconds)
    },
  )

internal fun billingPurchaseOutcome(
  code: PurchasesErrorCode,
  userCancelled: Boolean,
): BillingPurchaseOutcome =
  when {
    userCancelled || code == PurchasesErrorCode.PurchaseCancelledError -> BillingPurchaseOutcome.Cancelled
    code == PurchasesErrorCode.PaymentPendingError -> BillingPurchaseOutcome.Pending
    code == PurchasesErrorCode.ProductAlreadyPurchasedError -> BillingPurchaseOutcome.Purchased
    else -> BillingPurchaseOutcome.Failed(billingFailure(code))
  }

internal fun billingFailure(code: PurchasesErrorCode): BillingFailure =
  when (code) {
    PurchasesErrorCode.NetworkError,
    PurchasesErrorCode.OfflineConnectionError,
    -> BillingFailure.Network
    PurchasesErrorCode.PurchaseNotAllowedError,
    PurchasesErrorCode.InsufficientPermissionsError,
    PurchasesErrorCode.IneligibleError,
    -> BillingFailure.NotAllowed
    PurchasesErrorCode.ProductNotAvailableForPurchaseError -> BillingFailure.Unavailable
    else -> BillingFailure.Store
  }

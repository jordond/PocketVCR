package com.pocketvcr.core.platform.billing

import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.store.AppUserId
import com.pocketvcr.core.domain.store.BillingFailure
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.EntitlementId
import com.pocketvcr.core.domain.store.Entitlements
import com.pocketvcr.core.domain.store.Product
import com.pocketvcr.core.domain.store.ProductId
import com.pocketvcr.core.domain.store.PurchaseResult
import com.pocketvcr.core.domain.store.RestoreResult
import com.revenuecat.purchases.kmp.Purchases
import com.revenuecat.purchases.kmp.PurchasesDelegate
import com.revenuecat.purchases.kmp.configure
import com.revenuecat.purchases.kmp.models.CustomerInfo
import com.revenuecat.purchases.kmp.models.PurchasesError
import com.revenuecat.purchases.kmp.models.PurchasesErrorCode
import com.revenuecat.purchases.kmp.models.StoreProduct
import com.revenuecat.purchases.kmp.models.StoreTransaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.jvm.JvmInline
import kotlin.time.Instant

private val Log = Logger.withTag("RevenueCatBilling")

@JvmInline
internal value class RevenueCatApiKey(
  val value: String,
)

/**
 * The key of the RevenueCat project's Test Store, which sells products that exist only in the
 * dashboard. The SDK ends the app on purpose when a release build is configured with it, so it is
 * read in debug builds only, where it is the default (Internal settings can switch to the real store).
 */
private val TestStoreApiKey: RevenueCatApiKey? = RevenueCatApiKey("REDACTED")

/**
 * A release build sells from [storeApiKey]. A development build sells from the store [choice]
 * keeps, read before RevenueCat is configured, which is once for the run.
 */
internal fun revenueCatBilling(
  storeApiKey: RevenueCatApiKey?,
  choice: BillingStoreChoice,
  scope: CoroutineScope,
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
        val key = revenueCatApiKey(storeApiKey, TestStoreApiKey, isDebugBuild, choice.store.first())
        // Configured on the main thread, as the SDK registers for the app's lifecycle there.
        withContext(Dispatchers.Main) { key?.let(::RevenueCatBilling) ?: NoBilling }
      }
    }
  }

/** The key to configure with: [storeApiKey] in a release build, and the [chosen] store's in a development build, the other's when it has none. */
internal fun revenueCatApiKey(
  storeApiKey: RevenueCatApiKey?,
  testStoreApiKey: RevenueCatApiKey?,
  isDebugBuild: Boolean,
  chosen: BillingStore = BillingStore.Test,
): RevenueCatApiKey? =
  when {
    !isDebugBuild -> storeApiKey
    chosen == BillingStore.Test -> testStoreApiKey ?: storeApiKey
    else -> storeApiKey ?: testStoreApiKey
  }

internal class RevenueCatBilling(
  apiKey: RevenueCatApiKey,
) : Billing {
  private val active = MutableStateFlow<Entitlements?>(null)
  private val storeProducts = mutableMapOf<ProductId, StoreProduct>()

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

  override suspend fun products(ids: List<ProductId>): List<Product>? =
    storeProducts(ids)?.map { Product(ProductId(it.id), DisplayPrice(it.price.formatted)) }

  override suspend fun purchase(id: ProductId): PurchaseResult {
    val product =
      storeProducts[id]
        ?: (storeProducts(listOf(id)) ?: return PurchaseResult.Failed(BillingFailure.Network)).firstOrNull()
        ?: return PurchaseResult.Failed(BillingFailure.Unavailable)
    return suspendCoroutine { continuation ->
      purchases.purchase(
        storeProduct = product,
        onError = { error, userCancelled ->
          Log.w { "Purchase of ${id.value} did not complete: $error" }
          continuation.resume(purchaseResult(error.code, userCancelled))
        },
        onSuccess = { _, customerInfo ->
          accept(customerInfo)
          continuation.resume(PurchaseResult.Purchased)
        },
      )
    }
  }

  override suspend fun restore(): RestoreResult =
    suspendCoroutine { continuation ->
      purchases.restorePurchases(
        onError = { error ->
          Log.w { "Restore failed: $error" }
          continuation.resume(RestoreResult.Failed(billingFailure(error.code)))
        },
        onSuccess = { customerInfo ->
          accept(customerInfo)
          continuation.resume(RestoreResult.Restored(customerInfo.activeEntitlements()))
        },
      )
    }

  private suspend fun storeProducts(ids: List<ProductId>): List<StoreProduct>? =
    suspendCoroutine { continuation ->
      purchases.getProducts(
        productIds = ids.map(ProductId::value),
        onError = { error ->
          Log.w { "Products did not load: $error" }
          continuation.resume(null)
        },
        onSuccess = { found ->
          found.forEach { storeProducts[ProductId(it.id)] = it }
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

internal fun purchaseResult(
  code: PurchasesErrorCode,
  userCancelled: Boolean,
): PurchaseResult =
  when {
    userCancelled || code == PurchasesErrorCode.PurchaseCancelledError -> PurchaseResult.Cancelled
    code == PurchasesErrorCode.PaymentPendingError -> PurchaseResult.Pending
    code == PurchasesErrorCode.ProductAlreadyPurchasedError -> PurchaseResult.Purchased
    else -> PurchaseResult.Failed(billingFailure(code))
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

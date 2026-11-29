package com.pocketvcr.core.platform.billing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RevenueCatApiKeyTest {
  private val store = RevenueCatApiKey("store")
  private val testStore = RevenueCatApiKey("test")

  @Test
  fun revenueCatApiKey_debugBuildWithTestStoreKey_isTestStoreKey() {
    assertEquals(testStore, revenueCatApiKey(store, testStore, isDebugBuild = true))
  }

  @Test
  fun revenueCatApiKey_debugBuildWithoutTestStoreKey_isStoreKey() {
    assertEquals(store, revenueCatApiKey(store, testStoreApiKey = null, isDebugBuild = true))
  }

  @Test
  fun revenueCatApiKey_releaseBuild_neverTestStoreKey() {
    assertEquals(store, revenueCatApiKey(store, testStore, isDebugBuild = false))
    assertNull(revenueCatApiKey(storeApiKey = null, testStore, isDebugBuild = false))
  }

  @Test
  fun revenueCatApiKey_debugBuildChoosingThePlatformsStore_isStoreKey() {
    assertEquals(store, revenueCatApiKey(store, testStore, isDebugBuild = true, BillingEnvironment.Platform))
  }

  @Test
  fun revenueCatApiKey_debugBuildChoosingThePlatformsStoreWithoutItsKey_isTestStoreKey() {
    assertEquals(
      testStore,
      revenueCatApiKey(storeApiKey = null, testStore, isDebugBuild = true, BillingEnvironment.Platform),
    )
  }

  @Test
  fun revenueCatApiKey_releaseBuildChoosingTheTestStore_isStoreKey() {
    assertEquals(store, revenueCatApiKey(store, testStore, isDebugBuild = false, BillingEnvironment.Test))
  }
}

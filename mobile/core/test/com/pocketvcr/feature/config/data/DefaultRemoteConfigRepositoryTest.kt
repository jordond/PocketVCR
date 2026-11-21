package com.pocketvcr.feature.config.data

import com.pocketvcr.core.domain.config.FakeConfigContextSource
import com.pocketvcr.core.domain.config.FakeRemoteConfigOverride
import com.pocketvcr.core.domain.config.FakeRemoteConfigSource
import com.pocketvcr.core.domain.config.Promo
import com.pocketvcr.core.domain.config.PromoId
import com.pocketvcr.core.domain.config.RemoteConfig
import com.pocketvcr.core.domain.config.StoreDisplay
import com.pocketvcr.core.platform.store.MemoryStoreFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val RemoteConfigStore = "remote_config"

private fun document(id: String) = RemoteConfig(store = StoreDisplay(promos = listOf(Promo(PromoId(id), "card"))))

private val Stored = document("stored")
private val Fetched = document("fetched")
private val Forced = document("forced")

class DefaultRemoteConfigRepositoryTest {
  private val stores = MemoryStoreFactory()
  private val source = FakeRemoteConfigSource()
  private val contexts = FakeConfigContextSource()
  private val override = FakeRemoteConfigOverride()

  private fun TestScope.repository() =
    DefaultRemoteConfigRepository(stores, source, contexts, override, backgroundScope)

  private suspend fun store(config: RemoteConfig) =
    stores.create(RemoteConfigStore, RemoteConfig.serializer(), RemoteConfig()).update { config }

  @Test
  fun config_beforeTheStoreIsRead_isNull() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = DefaultRemoteConfigRepository(UnreadStoreFactory, source, contexts, override, backgroundScope)

      assertNull(repository.config.value)
    }

  @Test
  fun config_withNothingStoredOrFetched_isTheDefault() =
    runTest(UnconfinedTestDispatcher()) {
      assertEquals(RemoteConfig(), repository().config.value)
    }

  @Test
  fun config_withAStoredDocument_isTheStoredOne() =
    runTest(UnconfinedTestDispatcher()) {
      store(Stored)

      assertEquals(Stored, repository().config.value)
    }

  @Test
  fun refresh_aFetchedDocument_replacesTheStoredOneAndIsStored() =
    runTest(UnconfinedTestDispatcher()) {
      store(Stored)
      val repository = repository()

      source.document = Fetched
      repository.refresh()

      assertEquals(Fetched, repository.config.value)
      assertEquals(Fetched, stores.create(RemoteConfigStore, RemoteConfig.serializer(), RemoteConfig()).data.first())
      assertEquals(contexts.context, source.asked.last())
    }

  @Test
  fun refresh_nothingFetched_keepsTheStoredOne() =
    runTest(UnconfinedTestDispatcher()) {
      store(Stored)
      val repository = repository()

      repository.refresh()

      assertEquals(Stored, repository.config.value)
    }

  @Test
  fun refresh_theFetchThrows_keepsTheStoredOne() =
    runTest(UnconfinedTestDispatcher()) {
      store(Stored)
      source.failure = IllegalStateException("offline")
      val repository = repository()

      repository.refresh()

      assertEquals(Stored, repository.config.value)
    }

  @Test
  fun refresh_theContextThrows_keepsTheStoredOne() =
    runTest(UnconfinedTestDispatcher()) {
      store(Stored)
      contexts.failure = IllegalStateException("no id")
      source.document = Fetched
      val repository = repository()

      repository.refresh()

      assertEquals(Stored, repository.config.value)
      assertEquals(emptyList(), source.asked)
    }

  @Test
  fun refresh_theWriteThrows_keepsTheStoredOne() =
    runTest(UnconfinedTestDispatcher()) {
      store(Stored)
      source.document = Fetched
      val repository =
        DefaultRemoteConfigRepository(UnwritableStoreFactory(stores), source, contexts, override, backgroundScope)

      repository.refresh()

      assertEquals(Stored, repository.config.value)
    }

  @Test
  fun init_atLaunch_fetchesOnce() =
    runTest(UnconfinedTestDispatcher()) {
      source.document = Fetched

      val repository = repository()

      assertEquals(1, source.asked.size)
      assertEquals(Fetched, repository.config.value)
    }

  @Test
  fun config_overridden_winsOverStoredAndFetched() =
    runTest(UnconfinedTestDispatcher()) {
      store(Stored)
      val repository = repository()

      override.set(Forced)
      assertEquals(Forced, repository.config.value)

      source.document = Fetched
      repository.refresh()
      assertEquals(Forced, repository.config.value)

      override.set(null)
      assertEquals(Fetched, repository.config.value)
    }
}

package com.pocketvcr.feature.config.data

import com.pocketvcr.core.SetClock
import com.pocketvcr.core.domain.config.Assignment
import com.pocketvcr.core.domain.config.ConfigFetch
import com.pocketvcr.core.domain.config.ConfigSync
import com.pocketvcr.core.domain.config.ConfigTag
import com.pocketvcr.core.domain.config.FakeConfigContextSource
import com.pocketvcr.core.domain.config.FakeConfigServer
import com.pocketvcr.core.domain.config.FakeExperimentAttributes
import com.pocketvcr.core.domain.config.FakeRemoteConfigOverride
import com.pocketvcr.core.domain.config.FakeRemoteConfigSource
import com.pocketvcr.core.domain.config.Promo
import com.pocketvcr.core.domain.config.PromoId
import com.pocketvcr.core.domain.config.RemoteConfig
import com.pocketvcr.core.domain.config.ServerAddress
import com.pocketvcr.core.domain.config.StoreDisplay
import com.pocketvcr.core.domain.config.SyncOutcome
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.core.platform.store.MemoryStoreFactory
import com.pocketvcr.core.platform.store.StoreFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private const val RemoteConfigStore = "remote_config"

private fun document(id: String) = RemoteConfig(store = StoreDisplay(promos = listOf(Promo(PromoId(id), "card"))))

private val Stored = document("stored")
private val Fetched = document("fetched")
private val Forced = document("forced")

private val Launch = Instant.parse("2026-11-21T09:00:00Z")
private val Earlier = Instant.parse("2026-11-20T09:00:00Z")

private val StoredTag = ConfigTag("\"stored-tag\"")
private val FetchedTag = ConfigTag("\"fetched-tag\"")
private val FetchedAnswer = ConfigFetch.Changed(Fetched, FetchedTag, "{\"fetched\":true}")

class DefaultRemoteConfigRepositoryTest {
  private val stores = MemoryStoreFactory()
  private val source = FakeRemoteConfigSource()
  private val contexts = FakeConfigContextSource()
  private val override = FakeRemoteConfigOverride()
  private val foreground = FakeAppForeground()
  private val clock = SetClock(Launch)
  private var storeOpen = true
  private val server = FakeConfigServer()
  private val attributes = FakeExperimentAttributes()

  private fun TestScope.repository(factory: StoreFactory = stores) =
    DefaultRemoteConfigRepository(
      stores = factory,
      source = source,
      contexts = contexts,
      membership = FakeMembershipRepository(storeOpen = storeOpen),
      server = server,
      override = override,
      foreground = foreground,
      clock = clock,
      scope = backgroundScope,
      reporter = ExperimentReporter(factory, attributes, FakeMembershipRepository(storeOpen = storeOpen)),
    )

  private fun storedConfig() = stores.create(RemoteConfigStore, StoredConfig.serializer(), StoredConfig())

  private suspend fun store(record: StoredConfig) = storedConfig().update { record }

  private suspend fun stored(): StoredConfig = storedConfig().data.first()

  @Test
  fun config_beforeTheStoreIsRead_isNull() =
    runTest(UnconfinedTestDispatcher()) {
      assertNull(repository(UnreadStoreFactory).config.value)
    }

  @Test
  fun experiments_ofTheStoredAndThenTheFetchedDocument_areReported_andAnOverridesAreNot() =
    runTest(UnconfinedTestDispatcher()) {
      store(StoredConfig(Stored.copy(experiments = listOf(Assignment("flyer_after_tap", "keep")))))
      override.set(Forced.copy(experiments = listOf(Assignment("preview", "on"))))
      val repository = repository()

      source.answer =
        ConfigFetch.Changed(
          Fetched.copy(experiments = listOf(Assignment("flyer_after_tap", "put_away"))),
          FetchedTag,
          "{}",
        )
      repository.refresh()

      assertEquals(
        listOf(
          mapOf("exp_flyer_after_tap" to "keep"),
          mapOf("exp_flyer_after_tap" to "put_away"),
        ),
        attributes.sets,
      )
    }

  @Test
  fun config_withNothingStoredOrFetched_isTheDefault() =
    runTest(UnconfinedTestDispatcher()) {
      assertEquals(RemoteConfig(), repository().config.value)
    }

  @Test
  fun config_withAStoredDocument_isTheStoredOne() =
    runTest(UnconfinedTestDispatcher()) {
      store(StoredConfig(Stored))

      assertEquals(Stored, repository().config.value)
    }

  @Test
  fun refresh_changed_storesTheDocumentTagBodyAndTimeTogether() =
    runTest(UnconfinedTestDispatcher()) {
      store(StoredConfig(Stored, tag = StoredTag, lastSyncedAt = Earlier, raw = "{}"))
      val repository = repository()

      source.answer = FetchedAnswer
      clock.now = Launch + 1.minutes
      repository.refresh()

      assertEquals(Fetched, repository.config.value)
      assertEquals(StoredConfig(Fetched, FetchedTag, Launch + 1.minutes, "{\"fetched\":true}"), stored())
      assertEquals(ConfigSync(Launch + 1.minutes, "{\"fetched\":true}", SyncOutcome.Changed), repository.sync.value)
      assertEquals(contexts.context, source.asked.last())
    }

  @Test
  fun refresh_notModified_movesTheTime() =
    runTest(UnconfinedTestDispatcher()) {
      store(StoredConfig(Stored, tag = StoredTag, lastSyncedAt = Earlier))
      source.answer = ConfigFetch.NotModified

      val repository = repository()

      assertEquals(StoredConfig(Stored, StoredTag, Launch), stored())
      assertEquals(SyncOutcome.NotModified, repository.sync.value.last)
    }

  @Test
  fun refresh_failed_keepsEverything() =
    runTest(UnconfinedTestDispatcher()) {
      val record = StoredConfig(Stored, tag = StoredTag, lastSyncedAt = Earlier, raw = "{}")
      store(record)
      source.answer = ConfigFetch.Failed

      val repository = repository()

      assertEquals(record, stored())
      assertEquals(Stored, repository.config.value)
      assertEquals(SyncOutcome.Failed, repository.sync.value.last)
    }

  @Test
  fun refresh_none_writesNothing() =
    runTest(UnconfinedTestDispatcher()) {
      val record = StoredConfig(Stored, tag = StoredTag, lastSyncedAt = Earlier)
      store(record)
      source.answer = ConfigFetch.None

      val repository = repository()

      assertEquals(record, stored())
      assertEquals(SyncOutcome.NoServer, repository.sync.value.last)
    }

  @Test
  fun refresh_handsTheStoredTagToTheFetch() =
    runTest(UnconfinedTestDispatcher()) {
      source.answer = FetchedAnswer
      val repository = repository()

      repository.refresh()

      assertEquals(listOf(null, FetchedTag), source.tags)
    }

  @Test
  fun refresh_notModified_readsTheStoredBodyAgain() =
    runTest(UnconfinedTestDispatcher()) {
      // Stored by a release that could not read the promo; this one can, and the tag still matches.
      val body = """{"store":{"promos":[{"id":"stored","target":"card"}]}}"""
      store(StoredConfig(RemoteConfig(), tag = StoredTag, lastSyncedAt = Earlier, raw = body))
      source.answer = ConfigFetch.NotModified

      val repository = repository()

      assertEquals(Stored, repository.config.value)
      assertEquals(StoredConfig(Stored, StoredTag, Launch, body), stored())
    }

  @Test
  fun refresh_notModifiedWithABodyThatDoesNotRead_keepsTheDocument() =
    runTest(UnconfinedTestDispatcher()) {
      store(StoredConfig(Stored, tag = StoredTag, lastSyncedAt = Earlier, raw = "[]"))
      source.answer = ConfigFetch.NotModified

      repository()

      assertEquals(StoredConfig(Stored, StoredTag, Launch, "[]"), stored())
    }

  @Test
  fun useServer_dropsTheTagAndAsksTheNewServer() =
    runTest(UnconfinedTestDispatcher()) {
      store(StoredConfig(Stored, tag = StoredTag))
      val repository = repository()
      val local = ServerAddress.parse("https://worker.example.com")

      repository.useServer(local)

      assertEquals(local, server.chosen.value)
      assertEquals(listOf(StoredTag, null), source.tags)
    }

  @Test
  fun useServer_whileTheOldServerIsAsked_stopsItAndNeverStoresItsAnswer() =
    runTest(UnconfinedTestDispatcher()) {
      val gate = CompletableDeferred<Unit>()
      source.gate = gate
      source.answer = ConfigFetch.Changed(Stored, StoredTag, "{}")
      val repository = repository()
      val waiting = launch { repository.refresh() }

      source.gate = null
      source.answer = FetchedAnswer
      repository.useServer(ServerAddress.parse("https://worker.example.com"))
      gate.complete(Unit)
      waiting.join()

      assertEquals(2, source.asked.size)
      assertEquals(StoredConfig(Fetched, FetchedTag, Launch, "{\"fetched\":true}"), stored())
      assertEquals(false, waiting.isCancelled)
    }

  @Test
  fun useServer_inAReleaseBuild_changesNothing() =
    runTest(UnconfinedTestDispatcher()) {
      store(StoredConfig(Stored, tag = StoredTag))
      val repository =
        DefaultRemoteConfigRepository(
          stores = stores,
          source = source,
          contexts = contexts,
          membership = FakeMembershipRepository(),
          server = FakeConfigServer(available = false),
          override = override,
          foreground = foreground,
          clock = clock,
          scope = backgroundScope,
          reporter = ExperimentReporter(stores, attributes, FakeMembershipRepository()),
        )

      repository.useServer(ServerAddress.parse("https://worker.example.com"))

      assertEquals(StoredTag, stored().tag)
      assertEquals(1, source.asked.size)
    }

  @Test
  fun refresh_whereTheStoreIsClosed_asksNothing() =
    runTest(UnconfinedTestDispatcher()) {
      storeOpen = false
      source.answer = FetchedAnswer

      val repository = repository()
      repository.refresh()

      assertEquals(emptyList(), source.asked)
      assertEquals(RemoteConfig(), repository.config.value)
      assertEquals(SyncOutcome.NoServer, repository.sync.value.last)
    }

  @Test
  fun refresh_theFetchThrows_keepsTheStoredOne() =
    runTest(UnconfinedTestDispatcher()) {
      store(StoredConfig(Stored))
      source.failure = IllegalStateException("offline")
      val repository = repository()

      repository.refresh()

      assertEquals(Stored, repository.config.value)
      assertEquals(SyncOutcome.Failed, repository.sync.value.last)
    }

  @Test
  fun refresh_theContextThrows_keepsTheStoredOne() =
    runTest(UnconfinedTestDispatcher()) {
      store(StoredConfig(Stored))
      contexts.failure = IllegalStateException("no id")
      source.answer = FetchedAnswer
      val repository = repository()

      repository.refresh()

      assertEquals(Stored, repository.config.value)
      assertEquals(emptyList(), source.asked)
    }

  @Test
  fun refresh_theWriteThrows_keepsTheStoredOne() =
    runTest(UnconfinedTestDispatcher()) {
      store(StoredConfig(Stored))
      source.answer = FetchedAnswer
      val repository = repository(UnwritableStoreFactory(stores))

      repository.refresh()

      assertEquals(Stored, repository.config.value)
      assertEquals(SyncOutcome.Failed, repository.sync.value.last)
    }

  @Test
  fun init_atLaunch_fetchesOnce() =
    runTest(UnconfinedTestDispatcher()) {
      source.answer = FetchedAnswer

      val repository = repository()

      assertEquals(1, source.asked.size)
      assertEquals(Fetched, repository.config.value)
    }

  @Test
  fun refresh_twoAtOnce_makeOneRequest() =
    runTest(UnconfinedTestDispatcher()) {
      val gate = CompletableDeferred<Unit>()
      source.gate = gate
      source.answer = FetchedAnswer
      val repository = repository()

      val second = launch { repository.refresh() }
      gate.complete(Unit)
      second.join()

      assertEquals(1, source.asked.size)
      assertEquals(Fetched, repository.config.value)
    }

  @Test
  fun foreground_theFirstArrival_isTheLaunchAndAsksNothingMore() =
    runTest(UnconfinedTestDispatcher()) {
      source.answer = ConfigFetch.Failed
      repository()

      foreground.arrive()

      assertEquals(1, source.asked.size)
    }

  @Test
  fun foreground_aReturnUnderSixHours_asksNothing() =
    runTest(UnconfinedTestDispatcher()) {
      source.answer = FetchedAnswer
      repository()
      foreground.arrive()

      clock.now = Launch + 6.hours
      foreground.leave()
      foreground.arrive()

      assertEquals(1, source.asked.size)
    }

  @Test
  fun foreground_aReturnOverSixHours_asksAgain() =
    runTest(UnconfinedTestDispatcher()) {
      source.answer = FetchedAnswer
      repository()
      foreground.arrive()

      clock.now = Launch + 6.hours + 1.minutes
      foreground.leave()
      foreground.arrive()

      assertEquals(2, source.asked.size)
    }

  @Test
  fun foreground_aReturnAfterAFailure_asksAgain() =
    runTest(UnconfinedTestDispatcher()) {
      source.answer = ConfigFetch.Failed
      repository()
      foreground.arrive()

      foreground.leave()
      foreground.arrive()

      assertEquals(2, source.asked.size)
    }

  @Test
  fun config_overridden_winsOverStoredAndFetched() =
    runTest(UnconfinedTestDispatcher()) {
      store(StoredConfig(Stored))
      val repository = repository()

      override.set(Forced)
      assertEquals(Forced, repository.config.value)

      source.answer = FetchedAnswer
      repository.refresh()
      assertEquals(Forced, repository.config.value)

      override.set(null)
      assertEquals(Fetched, repository.config.value)
    }
}

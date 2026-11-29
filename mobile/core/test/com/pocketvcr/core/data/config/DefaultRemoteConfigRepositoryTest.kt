package com.pocketvcr.core.data.config

import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.model.app.ServerAddress
import com.pocketvcr.core.model.config.Assignment
import com.pocketvcr.core.model.config.ConfigSync
import com.pocketvcr.core.model.config.ExperimentKey
import com.pocketvcr.core.model.config.ExperimentVariant
import com.pocketvcr.core.model.config.Promo
import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.RemoteConfig
import com.pocketvcr.core.model.config.StoreDisplay
import com.pocketvcr.core.model.config.SyncOutcome
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.core.platform.billing.FakeExperimentAttributes
import com.pocketvcr.core.platform.storage.MemoryPersistedFactory
import com.pocketvcr.core.platform.storage.PersistedFactory
import com.pocketvcr.core.platform.storage.UnreadablePersistedFactory
import com.pocketvcr.core.platform.storage.UnwritablePersistedFactory
import com.pocketvcr.testing.SetClock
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

private const val RemoteConfigFile = "remote_config"

private fun document(id: String) = RemoteConfig(store = StoreDisplay(promos = listOf(Promo(PromoId(id), "card"))))

private val Stored = document("stored")
private val Fetched = document("fetched")
private val Forced = document("forced")

private val Launch = Instant.parse("2026-11-21T09:00:00Z")
private val Earlier = Instant.parse("2026-11-20T09:00:00Z")

private val StoredTag = ConfigTag("\"stored-tag\"")
private val FetchedTag = ConfigTag("\"fetched-tag\"")
private val FetchedAnswer = FetchOutcome.Changed(Fetched, FetchedTag, "{\"fetched\":true}")

class DefaultRemoteConfigRepositoryTest {
  private val persisted = MemoryPersistedFactory()
  private val source = FakeRemoteConfigSource()
  private val contexts = FakeConfigContextSource()
  private val override = FakeRemoteConfigOverride()
  private val foreground = FakeAppForeground()
  private val clock = SetClock(Launch)
  private var storeOpen = true
  private val server = FakeApiServer()
  private val attributes = FakeExperimentAttributes()

  private fun TestScope.repository(
    factory: PersistedFactory = persisted,
    started: Boolean = true,
  ) = DefaultRemoteConfigRepository(
    persisted = factory,
    source = source,
    contexts = contexts,
    membership = FakeMembershipRepository(storeOpen = storeOpen),
    server = server,
    override = override,
    foreground = foreground,
    clock = clock,
    scope = backgroundScope,
    reporter = ExperimentReporter(factory, attributes, FakeMembershipRepository(storeOpen = storeOpen)),
  ).also { if (started) it.start() }

  private fun persistedConfig() = persisted.create(RemoteConfigFile, ConfigRecord.serializer(), ConfigRecord())

  private suspend fun store(record: ConfigRecord) = persistedConfig().update { record }

  private suspend fun stored(): ConfigRecord = persistedConfig().data.first()

  @Test
  fun repository_notStarted_asksNothing() =
    runTest(UnconfinedTestDispatcher()) {
      repository(started = false)

      assertEquals(emptyList(), source.asked)
    }

  @Test
  fun start_calledTwice_asksOnce() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = repository(started = false)

      repository.start()
      repository.start()

      assertEquals(1, source.asked.size)
    }

  @Test
  fun config_beforeTheStoreIsRead_isNull() =
    runTest(UnconfinedTestDispatcher()) {
      assertNull(repository(UnreadablePersistedFactory).config.value)
    }

  @Test
  fun experiments_ofTheStoredAndThenTheFetchedDocument_areReportedAndAnOverridesAreNot() =
    runTest(UnconfinedTestDispatcher()) {
      store(
        ConfigRecord(
          Stored.copy(experiments = listOf(Assignment(ExperimentKey("flyer_after_tap"), ExperimentVariant("keep")))),
        ),
      )
      override.set(Forced.copy(experiments = listOf(Assignment(ExperimentKey("preview"), ExperimentVariant("on")))))
      val repository = repository()

      source.answer =
        FetchOutcome.Changed(
          Fetched.copy(
            experiments = listOf(Assignment(ExperimentKey("flyer_after_tap"), ExperimentVariant("put_away"))),
          ),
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
      store(ConfigRecord(Stored))

      assertEquals(Stored, repository().config.value)
    }

  @Test
  fun refresh_changed_storesTheDocumentTagBodyAndTimeTogether() =
    runTest(UnconfinedTestDispatcher()) {
      store(ConfigRecord(Stored, tag = StoredTag, lastSyncedAt = Earlier, raw = "{}"))
      val repository = repository()

      source.answer = FetchedAnswer
      clock.now = Launch + 1.minutes
      repository.refresh()

      assertEquals(Fetched, repository.config.value)
      assertEquals(ConfigRecord(Fetched, FetchedTag, Launch + 1.minutes, "{\"fetched\":true}"), stored())
      assertEquals(ConfigSync(Launch + 1.minutes, "{\"fetched\":true}", SyncOutcome.Changed), repository.sync.value)
      assertEquals(contexts.context, source.asked.last())
    }

  @Test
  fun refresh_notModified_movesTheTime() =
    runTest(UnconfinedTestDispatcher()) {
      store(ConfigRecord(Stored, tag = StoredTag, lastSyncedAt = Earlier))
      source.answer = FetchOutcome.NotModified

      val repository = repository()

      assertEquals(ConfigRecord(Stored, StoredTag, Launch), stored())
      assertEquals(SyncOutcome.NotModified, repository.sync.value.last)
    }

  @Test
  fun refresh_failed_keepsEverything() =
    runTest(UnconfinedTestDispatcher()) {
      val record = ConfigRecord(Stored, tag = StoredTag, lastSyncedAt = Earlier, raw = "{}")
      store(record)
      source.answer = FetchOutcome.Failed

      val repository = repository()

      assertEquals(record, stored())
      assertEquals(Stored, repository.config.value)
      assertEquals(SyncOutcome.Failed, repository.sync.value.last)
    }

  @Test
  fun refresh_none_writesNothing() =
    runTest(UnconfinedTestDispatcher()) {
      val record = ConfigRecord(Stored, tag = StoredTag, lastSyncedAt = Earlier)
      store(record)
      source.answer = FetchOutcome.None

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
      // Stored by a release that could not read the promo. This one can, and the tag still matches.
      val body = """{"store":{"promos":[{"id":"stored","target":"card"}]}}"""
      store(ConfigRecord(RemoteConfig(), tag = StoredTag, lastSyncedAt = Earlier, raw = body))
      source.answer = FetchOutcome.NotModified

      val repository = repository()

      assertEquals(Stored, repository.config.value)
      assertEquals(ConfigRecord(Stored, StoredTag, Launch, body), stored())
    }

  @Test
  fun refresh_notModifiedWithABodyThatDoesNotRead_keepsTheDocument() =
    runTest(UnconfinedTestDispatcher()) {
      store(ConfigRecord(Stored, tag = StoredTag, lastSyncedAt = Earlier, raw = "[]"))
      source.answer = FetchOutcome.NotModified

      repository()

      assertEquals(ConfigRecord(Stored, StoredTag, Launch, "[]"), stored())
    }

  @Test
  fun useServer_dropsTheTagAndAsksTheNewServer() =
    runTest(UnconfinedTestDispatcher()) {
      store(ConfigRecord(Stored, tag = StoredTag))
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
      source.answer = FetchOutcome.Changed(Stored, StoredTag, "{}")
      val repository = repository()
      val waiting = launch { repository.refresh() }

      source.gate = null
      source.answer = FetchedAnswer
      repository.useServer(ServerAddress.parse("https://worker.example.com"))
      gate.complete(Unit)
      waiting.join()

      assertEquals(2, source.asked.size)
      assertEquals(ConfigRecord(Fetched, FetchedTag, Launch, "{\"fetched\":true}"), stored())
      assertEquals(false, waiting.isCancelled)
    }

  @Test
  fun useServer_inAReleaseBuild_changesNothing() =
    runTest(UnconfinedTestDispatcher()) {
      store(ConfigRecord(Stored, tag = StoredTag))
      val repository =
        DefaultRemoteConfigRepository(
          persisted = persisted,
          source = source,
          contexts = contexts,
          membership = FakeMembershipRepository(),
          server = FakeApiServer(available = false),
          override = override,
          foreground = foreground,
          clock = clock,
          scope = backgroundScope,
          reporter = ExperimentReporter(persisted, attributes, FakeMembershipRepository()),
        ).also { it.start() }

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
      store(ConfigRecord(Stored))
      source.failure = IllegalStateException("offline")
      val repository = repository()

      repository.refresh()

      assertEquals(Stored, repository.config.value)
      assertEquals(SyncOutcome.Failed, repository.sync.value.last)
    }

  @Test
  fun refresh_theContextThrows_keepsTheStoredOne() =
    runTest(UnconfinedTestDispatcher()) {
      store(ConfigRecord(Stored))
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
      store(ConfigRecord(Stored))
      source.answer = FetchedAnswer
      val repository = repository(UnwritablePersistedFactory(persisted))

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
      source.answer = FetchOutcome.Failed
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
      source.answer = FetchOutcome.Failed
      repository()
      foreground.arrive()

      foreground.leave()
      foreground.arrive()

      assertEquals(2, source.asked.size)
    }

  @Test
  fun config_overridden_winsOverStoredAndFetched() =
    runTest(UnconfinedTestDispatcher()) {
      store(ConfigRecord(Stored))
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

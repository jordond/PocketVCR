package com.pocketvcr.core.data.config

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.app.ServerAddress
import com.pocketvcr.core.model.config.ConfigSync
import com.pocketvcr.core.model.config.RemoteConfig
import com.pocketvcr.core.model.config.SyncOutcome
import com.pocketvcr.core.platform.app.AppForeground
import com.pocketvcr.core.platform.storage.PersistedFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

private const val FileName = "remote_config"

private val Log = Logger.withTag("RemoteConfig")

private val SyncInterval = 6.hours

/**
 * Keeps [document] and [tag] in one record, since an ETag is true only of the document it was served
 * with. [raw] is the body as the server sent it.
 */
@Serializable
internal data class ConfigRecord(
  val document: RemoteConfig = RemoteConfig(),
  val tag: ConfigTag? = null,
  val lastSyncedAt: Instant? = null,
  val raw: String? = null,
)

/**
 * Lets an override win over the bundled default, the stored document and a fetched one. Never asks
 * where the store is closed. The stored document's experiment arms go to [reporter] each time they
 * change.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultRemoteConfigRepository(
  persisted: PersistedFactory,
  private val source: RemoteConfigSource,
  private val contexts: ConfigContextSource,
  private val membership: MembershipRepository,
  private val server: ApiServer,
  override: RemoteConfigOverride,
  private val foreground: AppForeground,
  private val clock: Clock,
  private val scope: CoroutineScope,
  private val reporter: ExperimentReporter,
) : RemoteConfigRepository {
  private val store = persisted.create(FileName, ConfigRecord.serializer(), ConfigRecord())

  private val last = MutableStateFlow<SyncOutcome?>(null)

  private val lock = Mutex()

  private var running: Deferred<Unit>? = null

  override val config: StateFlow<RemoteConfig?> =
    combine(store.data, override.config) { stored, forced -> forced ?: stored.document }
      .stateIn(scope, SharingStarted.Eagerly, null)

  override val sync: StateFlow<ConfigSync> =
    combine(store.data, last) { stored, outcome -> ConfigSync(stored.lastSyncedAt, stored.raw, outcome) }
      .stateIn(scope, SharingStarted.Eagerly, ConfigSync())

  @OptIn(ExperimentalAtomicApi::class)
  private val started = AtomicBoolean(false)

  @OptIn(ExperimentalAtomicApi::class)
  override fun start() {
    if (!started.compareAndSet(expectedValue = false, newValue = true)) return
    scope.launch { refresh() }
    // The first arrival is the launch itself, which has asked already.
    scope.launch { foreground.arrivals.filter { it > 1 }.collect { if (stale()) refresh() } }
    // The server's arms, never an override's: a preview is not an arm the install is in.
    scope.launch {
      store.data
        .map { it.document.experiments }
        .distinctUntilChanged()
        .collect { reporter.report(it) }
    }
  }

  override suspend fun refresh() {
    // The request runs in the app's scope, so a caller that leaves does not end it for the others waiting.
    val request = lock.withLock { running?.takeIf { it.isActive } ?: scope.async { ask() }.also { running = it } }
    try {
      request.await()
    } catch (stopped: CancellationException) {
      // A change of server stops the request, and a caller that is itself still going goes on.
      currentCoroutineContext().ensureActive()
    }
  }

  override suspend fun useServer(address: ServerAddress?) {
    if (!server.available) return
    lock.withLock {
      running?.cancelAndJoin()
      running = null
      nullOnFailure(Log, "Could not change the display config's server") {
        server.choose(address)
        store.update { it.copy(tag = null) }
      }
    }
    refresh()
  }

  private suspend fun stale(): Boolean {
    val syncedAt = store.data.first().lastSyncedAt ?: return true
    return clock.now() - syncedAt > SyncInterval
  }

  // Runs in the app's scope, which a failure must not end: the app stays on what it has.
  private suspend fun ask() {
    if (!membership.storeOpen) {
      last.value = SyncOutcome.NoServer
      return
    }
    val fetched =
      nullOnFailure(Log, "Could not fetch the display config") {
        source.fetch(contexts.current(), store.data.first().tag)
      } ?: FetchOutcome.Failed
    val now = clock.now()
    val written =
      nullOnFailure(Log, "Could not store the display config") {
        when (fetched) {
          is FetchOutcome.Changed -> store.update { ConfigRecord(fetched.config, fetched.tag, now, fetched.raw) }
          FetchOutcome.NotModified -> store.update { it.unchanged(now) }
          FetchOutcome.Failed, FetchOutcome.None -> Unit
        }
      }
    last.value = if (written == null) SyncOutcome.Failed else fetched.outcome
  }
}

// The server's document is the one held, so only the time moves. The document is read again from the
// body as received: the tag hashes the body alone, so after an update this release may read more of the
// same body than the one that stored it.
private fun ConfigRecord.unchanged(now: Instant): ConfigRecord =
  copy(document = raw?.let(RemoteConfig::parse) ?: document, lastSyncedAt = now)

private val FetchOutcome.outcome: SyncOutcome
  get() =
    when (this) {
      is FetchOutcome.Changed -> SyncOutcome.Changed
      FetchOutcome.NotModified -> SyncOutcome.NotModified
      FetchOutcome.Failed -> SyncOutcome.Failed
      FetchOutcome.None -> SyncOutcome.NoServer
    }

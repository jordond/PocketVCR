package com.pocketvcr.feature.config.data

import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.ConfigContextSource
import com.pocketvcr.core.domain.config.ConfigFetch
import com.pocketvcr.core.domain.config.ConfigServer
import com.pocketvcr.core.domain.config.ConfigSync
import com.pocketvcr.core.domain.config.ConfigTag
import com.pocketvcr.core.domain.config.RemoteConfig
import com.pocketvcr.core.domain.config.RemoteConfigOverride
import com.pocketvcr.core.domain.config.RemoteConfigRepository
import com.pocketvcr.core.domain.config.RemoteConfigSource
import com.pocketvcr.core.domain.config.ServerAddress
import com.pocketvcr.core.domain.config.SyncOutcome
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.platform.app.AppForeground
import com.pocketvcr.core.platform.store.StoreFactory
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
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

private const val StoreName = "remote_config"

private val Log = Logger.withTag("RemoteConfig")

/** How long the stored document goes unchecked before a return to the front asks again. */
internal val SyncInterval = 6.hours

/**
 * The document and what came with it. The ETag is true only of the document it was served with, so
 * the two are written together.
 */
@Serializable
internal data class StoredConfig(
  val document: RemoteConfig = RemoteConfig(),
  val tag: ConfigTag? = null,
  val lastSyncedAt: Instant? = null,
  /** The body as the server sent it, for the internal settings. */
  val raw: String? = null,
)

/**
 * The bundled default, then the stored document, then a fetched one, which is stored; an override
 * wins over all three. It asks at launch and on a return to the front once the last answer is
 * [SyncInterval] old, and never where the store is closed. The stored document's
 * experiment arms go to [reporter] each time they change.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultRemoteConfigRepository(
  stores: StoreFactory,
  private val source: RemoteConfigSource,
  private val contexts: ConfigContextSource,
  private val membership: MembershipRepository,
  private val server: ConfigServer,
  override: RemoteConfigOverride,
  foreground: AppForeground,
  private val clock: Clock,
  private val scope: CoroutineScope,
  private val reporter: ExperimentReporter,
) : RemoteConfigRepository {
  private val store = stores.create(StoreName, StoredConfig.serializer(), StoredConfig())

  private val last = MutableStateFlow<SyncOutcome?>(null)

  private val lock = Mutex()

  private var running: Deferred<Unit>? = null

  override val config: StateFlow<RemoteConfig?> =
    combine(store.data, override.config) { stored, forced -> forced ?: stored.document }
      .stateIn(scope, SharingStarted.Eagerly, null)

  override val sync: StateFlow<ConfigSync> =
    combine(store.data, last) { stored, outcome -> ConfigSync(stored.lastSyncedAt, stored.raw, outcome) }
      .stateIn(scope, SharingStarted.Eagerly, ConfigSync())

  init {
    // Asked once at launch, beside the prices.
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
      // A change of server stops the request; a caller that is itself still going goes on.
      currentCoroutineContext().ensureActive()
    }
  }

  override suspend fun useServer(address: ServerAddress?) {
    if (!server.available) return
    lock.withLock {
      // Stopped and finished before the server changes, so no answer of the old server is stored after.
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

  /** It runs in the app's scope, which a failure must not end: the app stays on what it has. */
  private suspend fun ask() {
    if (!membership.storeOpen) {
      last.value = SyncOutcome.NoServer
      return
    }
    val fetched =
      nullOnFailure(Log, "Could not fetch the display config") {
        source.fetch(contexts.current(), store.data.first().tag)
      } ?: ConfigFetch.Failed
    val now = clock.now()
    val written =
      nullOnFailure(Log, "Could not store the display config") {
        when (fetched) {
          is ConfigFetch.Changed -> store.update { StoredConfig(fetched.config, fetched.tag, now, fetched.raw) }
          ConfigFetch.NotModified -> store.update { it.unchanged(now) }
          ConfigFetch.Failed, ConfigFetch.None -> Unit
        }
      }
    last.value = if (written == null) SyncOutcome.Failed else fetched.outcome
  }
}

/**
 * The server's document is the one held, so only the time moves. The document is read again from
 * the body as received: the tag hashes the body alone, so after an update this release may read
 * more of the same body than the one that stored it.
 */
private fun StoredConfig.unchanged(now: Instant): StoredConfig =
  copy(document = raw?.let(RemoteConfig::parse) ?: document, lastSyncedAt = now)

private val ConfigFetch.outcome: SyncOutcome
  get() =
    when (this) {
      is ConfigFetch.Changed -> SyncOutcome.Changed
      ConfigFetch.NotModified -> SyncOutcome.NotModified
      ConfigFetch.Failed -> SyncOutcome.Failed
      ConfigFetch.None -> SyncOutcome.NoServer
    }

package com.pocketvcr.feature.config.data

import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.ConfigContextSource
import com.pocketvcr.core.domain.config.RemoteConfig
import com.pocketvcr.core.domain.config.RemoteConfigOverride
import com.pocketvcr.core.domain.config.RemoteConfigRepository
import com.pocketvcr.core.domain.config.RemoteConfigSource
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.platform.store.StoreFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val StoreName = "remote_config"

private val Log = Logger.withTag("RemoteConfig")

/** The bundled default, then the stored document, then a fetched one, which is stored; an override wins over all three. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultRemoteConfigRepository(
  stores: StoreFactory,
  private val source: RemoteConfigSource,
  private val contexts: ConfigContextSource,
  override: RemoteConfigOverride,
  scope: CoroutineScope,
) : RemoteConfigRepository {
  private val store = stores.create(StoreName, RemoteConfig.serializer(), RemoteConfig())

  override val config: StateFlow<RemoteConfig?> =
    combine(store.data, override.config) { stored, forced -> forced ?: stored }
      .stateIn(scope, SharingStarted.Eagerly, null)

  init {
    // Asked once at launch, beside the prices.
    scope.launch { refresh() }
  }

  override suspend fun refresh() {
    // It runs in the app's scope, which a failure must not end: the app stays on what it has.
    val fetched =
      nullOnFailure(Log, "Could not fetch the display config") { source.fetch(contexts.current()) } ?: return
    nullOnFailure(Log, "Could not store the display config") { store.update { fetched } }
  }
}

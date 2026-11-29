package com.pocketvcr.core.data.config

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.app.ServerAddress
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.app.BuildConfig
import com.pocketvcr.core.platform.storage.PersistedFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

private const val FileName = "config_server"

@Serializable
internal data class ChosenServer(
  val url: String? = null,
)

/**
 * Keeps the chosen address across launches, so a phone pointed at a test server stays on it.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class DefaultApiServer(
  appInfo: AppInfo,
  persisted: PersistedFactory,
  override val builtIn: ServerAddress?,
) : ApiServer {
  @Inject
  constructor(
    appInfo: AppInfo,
    persisted: PersistedFactory,
  ) : this(appInfo, persisted, ServerAddress.parse(BuildConfig.ApiUrl))

  override val available: Boolean = appInfo.isDebugBuild

  private val store = persisted.create(FileName, ChosenServer.serializer(), ChosenServer())

  // Parsed here, so an address stored by a build that read it differently falls back to the built-in one.
  override val chosen: Flow<ServerAddress?> =
    if (available) store.data.map { stored -> stored.url?.let(ServerAddress::parse) } else flowOf(null)

  override suspend fun address(): ServerAddress? = chosen.first() ?: builtIn

  override suspend fun choose(address: ServerAddress?) {
    if (!available) return
    store.update { ChosenServer(address?.value) }
  }
}

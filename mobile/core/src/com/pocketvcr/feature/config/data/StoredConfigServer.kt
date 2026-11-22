package com.pocketvcr.feature.config.data

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.ConfigServer
import com.pocketvcr.core.domain.config.ServerAddress
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.store.StoreFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

private const val StoreName = "config_server"

@Serializable
internal data class ChosenServer(
  val url: String? = null,
)

/** Kept across launches, so a phone pointed at a test server stays on it. Never read in a release build. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class StoredConfigServer(
  appInfo: AppInfo,
  stores: StoreFactory,
) : ConfigServer {
  override val available: Boolean = appInfo.isDebugBuild

  private val store = stores.create(StoreName, ChosenServer.serializer(), ChosenServer())

  // Parsed here, so an address stored by a build that read it differently is production again.
  override val chosen: Flow<ServerAddress?> =
    if (available) store.data.map { stored -> stored.url?.let(ServerAddress::parse) } else flowOf(null)

  override suspend fun address(): ServerAddress = chosen.first() ?: ServerAddress.Production

  override suspend fun choose(address: ServerAddress?) {
    if (!available) return
    store.update { ChosenServer(address?.value) }
  }
}

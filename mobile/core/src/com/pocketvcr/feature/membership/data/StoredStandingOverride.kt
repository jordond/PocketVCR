package com.pocketvcr.feature.membership.data

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StandingOverride
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.store.StoreFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

private const val StoreName = "membership_override"

@Serializable
internal data class StoredOverride(
  val standing: Standing? = null,
)

/** Kept across launches, so a desktop build does not have to be switched every time it starts. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class StoredStandingOverride(
  appInfo: AppInfo,
  stores: StoreFactory,
  private val scope: CoroutineScope,
) : StandingOverride {
  private val store = stores.create(StoreName, StoredOverride.serializer(), StoredOverride())

  override val available: Boolean = appInfo.isDebugBuild

  override val standing: StateFlow<Standing?> =
    store.data
      .map { stored -> stored.standing.takeIf { available } }
      .stateIn(scope, SharingStarted.Eagerly, null)

  override fun set(standing: Standing?) {
    if (!available) return
    scope.launch { store.update { StoredOverride(standing) } }
  }
}

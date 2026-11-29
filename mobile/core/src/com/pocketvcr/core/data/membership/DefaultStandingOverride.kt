package com.pocketvcr.core.data.membership

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.storage.PersistedFactory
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

private const val FileName = "membership_override"

@Serializable
private data class StandingOverrideRecord(
  val standing: Standing? = null,
)

/**
 * Keeps the override across launches, so a desktop build does not have to be switched every time it
 * starts.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultStandingOverride(
  appInfo: AppInfo,
  persisted: PersistedFactory,
  private val scope: CoroutineScope,
) : StandingOverride {
  private val store = persisted.create(FileName, StandingOverrideRecord.serializer(), StandingOverrideRecord())

  override val available: Boolean = appInfo.isDebugBuild

  override val standing: StateFlow<Standing?> =
    store.data
      .map { stored -> stored.standing.takeIf { available } }
      .stateIn(scope, SharingStarted.Eagerly, null)

  override fun set(standing: Standing?) {
    if (!available) return
    scope.launch { store.update { StandingOverrideRecord(standing) } }
  }
}

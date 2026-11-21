package com.pocketvcr.feature.config.data

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.RemoteConfig
import com.pocketvcr.core.domain.config.RemoteConfigOverride
import com.pocketvcr.core.platform.app.AppInfo
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Held for the run only, so a relaunch is back on the real document. It does nothing in a release build. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class MemoryRemoteConfigOverride(
  appInfo: AppInfo,
) : RemoteConfigOverride {
  override val available: Boolean = appInfo.isDebugBuild

  private val forced = MutableStateFlow<RemoteConfig?>(null)

  override val config: StateFlow<RemoteConfig?> = forced.asStateFlow()

  override fun set(config: RemoteConfig?) {
    if (available) forced.value = config
  }
}

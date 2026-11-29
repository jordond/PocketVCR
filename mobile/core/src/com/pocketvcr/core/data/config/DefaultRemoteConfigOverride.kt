package com.pocketvcr.core.data.config

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.config.RemoteConfig
import com.pocketvcr.core.platform.app.AppInfo
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds the override for the run only, so a relaunch is back on the real document. Does nothing in a
 * release build.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultRemoteConfigOverride(
  appInfo: AppInfo,
) : RemoteConfigOverride {
  override val available: Boolean = appInfo.isDebugBuild

  private val forced = MutableStateFlow<RemoteConfig?>(null)

  override val config: StateFlow<RemoteConfig?> = forced.asStateFlow()

  override fun set(config: RemoteConfig?) {
    if (available) forced.value = config
  }
}

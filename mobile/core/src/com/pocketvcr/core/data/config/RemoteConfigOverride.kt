package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.config.RemoteConfig
import kotlinx.coroutines.flow.StateFlow

/**
 * Lets a development build preview a document without a backend. A non-null [config] wins over the
 * stored and fetched documents.
 */
internal interface RemoteConfigOverride {
  val available: Boolean

  val config: StateFlow<RemoteConfig?>

  fun set(config: RemoteConfig?)
}

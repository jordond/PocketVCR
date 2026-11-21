package com.pocketvcr.core.domain.config

import com.pocketvcr.core.domain.app.AppPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** [initial] null is a document not read yet. */
class FakeRemoteConfigRepository(
  initial: RemoteConfig? = RemoteConfig(),
) : RemoteConfigRepository {
  override val config = MutableStateFlow(initial)
  var refreshes = 0

  override suspend fun refresh() {
    refreshes++
  }
}

/** [initial] null is a state not read yet. */
class FakeStoreDisplayRepository(
  initial: StoreDisplayState? = StoreDisplayState(),
) : StoreDisplayRepository {
  override val state = MutableStateFlow(initial)

  override suspend fun dismiss(promo: PromoId) =
    state.update {
      it.orEmpty().let { s ->
        s.copy(
          dismissed =
            s.dismissed + promo,
        )
      }
    }

  override suspend fun see(promos: Collection<PromoId>) =
    state.update {
      it.orEmpty().let { s ->
        s.copy(
          seen =
            s.seen + promos,
        )
      }
    }

  override suspend fun forget() {
    state.value = StoreDisplayState()
  }
}

private fun StoreDisplayState?.orEmpty() = this ?: StoreDisplayState()

class FakeRemoteConfigOverride(
  override val available: Boolean = true,
) : RemoteConfigOverride {
  override val config = MutableStateFlow<RemoteConfig?>(null)

  override fun set(config: RemoteConfig?) {
    if (available) this.config.value = config
  }
}

class FakeRemoteConfigSource(
  var document: RemoteConfig? = null,
) : RemoteConfigSource {
  val asked = mutableListOf<ConfigContext>()

  /** Thrown by a fetch in place of an answer. */
  var failure: Exception? = null

  override suspend fun fetch(context: ConfigContext): RemoteConfig? {
    asked += context
    failure?.let { throw it }
    return document
  }
}

class FakeConfigContextSource(
  var context: ConfigContext =
    ConfigContext(
      installId = InstallId("install-1"),
      platform = AppPlatform.Android,
      appVersion = null,
      build = null,
      locale = "en-CA",
      member = false,
    ),
) : ConfigContextSource {
  /** Thrown in place of a context. */
  var failure: Exception? = null

  override suspend fun current(): ConfigContext = failure?.let { throw it } ?: context
}

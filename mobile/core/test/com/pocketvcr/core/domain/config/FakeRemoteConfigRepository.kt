package com.pocketvcr.core.domain.config

import com.pocketvcr.core.domain.app.AppPlatform
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** [initial] null is a document not read yet. */
class FakeRemoteConfigRepository(
  initial: RemoteConfig? = RemoteConfig(),
) : RemoteConfigRepository {
  override val config = MutableStateFlow(initial)
  override val sync = MutableStateFlow(ConfigSync())
  var refreshes = 0
  val serversUsed = mutableListOf<ServerAddress?>()

  override suspend fun refresh() {
    refreshes++
  }

  override suspend fun useServer(address: ServerAddress?) {
    serversUsed += address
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
  var answer: ConfigFetch = ConfigFetch.Failed,
) : RemoteConfigSource {
  val asked = mutableListOf<ConfigContext>()

  /** The tag each fetch was handed, in order. */
  val tags = mutableListOf<ConfigTag?>()

  /** Thrown by a fetch in place of an answer. */
  var failure: Exception? = null

  /** Completed by a test to let a fetch that is under way answer. Null answers at once. */
  var gate: CompletableDeferred<Unit>? = null

  override suspend fun fetch(
    context: ConfigContext,
    tag: ConfigTag?,
  ): ConfigFetch {
    asked += context
    tags += tag
    // Taken now, so a request that is held answers what it would have when it was made.
    val answer = answer
    gate?.await()
    failure?.let { throw it }
    return answer
  }
}

class FakeConfigServer(
  override val available: Boolean = true,
) : ConfigServer {
  override val chosen = MutableStateFlow<ServerAddress?>(null)

  override suspend fun address(): ServerAddress = chosen.value ?: ServerAddress.Production

  override suspend fun choose(address: ServerAddress?) {
    if (available) chosen.value = address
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

  /** How many times [current] was called. */
  var reads = 0
    private set

  override suspend fun current(): ConfigContext {
    reads++
    return failure?.let { throw it } ?: context
  }
}

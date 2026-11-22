package com.pocketvcr.core.domain.config

import com.pocketvcr.core.domain.app.AppBuild
import com.pocketvcr.core.domain.app.AppPlatform
import com.pocketvcr.core.domain.app.AppVersion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import kotlin.time.Instant

/**
 * The display config this install uses. It starts on the last document stored, else the
 * default, so no screen waits on the network for it.
 */
interface RemoteConfigRepository {
  /**
   * Null until the stored document has been read, so that a placement it switches off is not
   * drawn for a frame at launch. Then the stored document, else the default.
   */
  val config: StateFlow<RemoteConfig?>

  /** What the internal settings show of the server's answers. */
  val sync: StateFlow<ConfigSync>

  /**
   * Asks the source for a newer document, and keeps it when one comes. A failure is logged, never
   * thrown. A refresh asked for while one is under way waits for that one and asks nothing more.
   */
  suspend fun refresh()

  /**
   * Points a development build at [address], or back at production for null, and asks it at once.
   * A request under way to the old server is stopped first, so nothing it answers is stored, and
   * the stored tag is dropped, since it was the old server's. A release build ignores it.
   */
  suspend fun useServer(address: ServerAddress?)
}

/** The stored document's history with the server. */
data class ConfigSync(
  /** When the server last answered with a document or a "not modified", null while it never has. */
  val lastSyncedAt: Instant? = null,
  /** The last document's body as the server sent it, null while nothing has been fetched. */
  val raw: String? = null,
  /** How the last request of this run ended, null while none has. */
  val last: SyncOutcome? = null,
)

enum class SyncOutcome { Changed, NotModified, Failed, NoServer }

/** A development build's way to preview a document without a backend. It wins over stored and fetched ones. */
interface RemoteConfigOverride {
  val available: Boolean

  /** The document to use in place of the repository's, or null to use the repository's. */
  val config: StateFlow<RemoteConfig?>

  fun set(config: RemoteConfig?)
}

/** Where a document comes from: the api on the phones, nothing on desktop and web. */
interface RemoteConfigSource {
  /** The document meant for [context]. [tag] is the stored document's, which the source may be told is still current. */
  suspend fun fetch(
    context: ConfigContext,
    tag: ConfigTag?,
  ): ConfigFetch
}

/** How a fetch ended. It never throws, except to pass a cancellation on. */
sealed interface ConfigFetch {
  /** A document the app can read, with the tag it was served under and the body as received. */
  data class Changed(
    val config: RemoteConfig,
    val tag: ConfigTag?,
    val raw: String,
  ) : ConfigFetch

  /** The stored document is still the one meant for this install. */
  data object NotModified : ConfigFetch

  /** No answer, or one that cannot be read. The app keeps what it has. */
  data object Failed : ConfigFetch

  /** There is no server to ask here (web, desktop, the store closed). */
  data object None : ConfigFetch
}

/** The `ETag` a document was served under, kept as the server wrote it, quotes and all. */
@Serializable
@JvmInline
value class ConfigTag(
  val value: String,
)

/** Where the api is: a scheme, a host and perhaps a port, with no trailing slash. */
@JvmInline
value class ServerAddress private constructor(
  val value: String,
) {
  companion object {
    val Production: ServerAddress = ServerAddress("https://api.pocketvcr.com")

    /** [text] as an address, or null when it is not an `http` or `https` one with a host. */
    fun parse(text: String): ServerAddress? {
      val trimmed = text.trim().trimEnd('/')
      val host = listOf("https://", "http://").firstNotNullOfOrNull { trimmed.afterPrefix(it) }
      return if (host.isNullOrEmpty() || host.any { it.isWhitespace() || it == '/' }) null else ServerAddress(trimmed)
    }

    private fun String.afterPrefix(prefix: String): String? =
      if (startsWith(prefix, ignoreCase = true)) substring(prefix.length) else null
  }
}

/** The api's address: production unless a development build was pointed elsewhere. */
interface ConfigServer {
  /** False in a release build, which always asks production. */
  val available: Boolean

  /** The address a development build chose, or null for production. */
  val chosen: Flow<ServerAddress?>

  /** The address to ask now. */
  suspend fun address(): ServerAddress

  /** Points a development build at [address], or back at production for null. A release build ignores it. */
  suspend fun choose(address: ServerAddress?)
}

/** This install, the id the server targets and buckets it by. */
@JvmInline
value class InstallId(
  val value: String,
)

/** What the server needs to pick a document for this install. Nothing about the customer's videos. */
data class ConfigContext(
  /** The app's own random id, made once and kept, and never the store's id for the customer. */
  val installId: InstallId,
  val platform: AppPlatform,
  val appVersion: AppVersion?,
  /** Null where the platform does not say. */
  val build: AppBuild?,
  /** A BCP 47 language tag. */
  val locale: String,
  val member: Boolean,
)

/** Makes the [ConfigContext] for a fetch. */
interface ConfigContextSource {
  suspend fun current(): ConfigContext
}

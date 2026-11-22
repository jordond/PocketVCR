package com.pocketvcr.feature.config.data

import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.config.ConfigContext
import com.pocketvcr.core.domain.config.ConfigFetch
import com.pocketvcr.core.domain.config.ConfigServer
import com.pocketvcr.core.domain.config.ConfigTag
import com.pocketvcr.core.domain.config.RemoteConfig
import com.pocketvcr.core.domain.config.RemoteConfigSource
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private val Log = Logger.withTag("HttpRemoteConfigSource")

/** How long a request, its connection and each read may take before the app gives up on it. */
internal val ConfigTimeout = 10.seconds

/** Set by hand so the engine's own, which names the operating system's version, is not sent. */
private const val UserAgent = "PocketVCR"

/** The names `packages/shared` exports as `RequestHeader`, which the Worker reads. */
internal object ConfigHeader {
  const val Install = "X-PVCR-Install"
  const val Platform = "X-PVCR-Platform"
  const val Version = "X-PVCR-Version"
  const val Build = "X-PVCR-Build"
  const val Locale = "X-PVCR-Locale"
  const val Member = "X-PVCR-Member"
}

/**
 * Asks the api's `GET /v1/config` (docs/api.md, "Serving"). It sends the install's facts, one header
 * each, and the stored document's ETag, and never retries: the next launch or return asks again.
 * No cookie, cache or logging plugin is installed, and the user agent is a plain name, so nothing
 * else is sent or kept.
 *
 * The client is made on the first fetch and kept for the app's life. [engine] makes its engine,
 * OkHttp on android and Darwin on ios. [timeout] is [ConfigTimeout] outside the tests.
 */
internal class HttpRemoteConfigSource(
  private val server: ConfigServer,
  timeout: Duration = ConfigTimeout,
  engine: () -> HttpClientEngine,
) : RemoteConfigSource {
  private val client by lazy {
    HttpClient(engine()) {
      install(HttpTimeout) {
        requestTimeoutMillis = timeout.inWholeMilliseconds
        connectTimeoutMillis = timeout.inWholeMilliseconds
        socketTimeoutMillis = timeout.inWholeMilliseconds
      }
    }
  }

  override suspend fun fetch(
    context: ConfigContext,
    tag: ConfigTag?,
  ): ConfigFetch =
    try {
      val response =
        client.get("${server.address().value}/v1/config") {
          header(HttpHeaders.UserAgent, UserAgent)
          header(ConfigHeader.Install, context.installId.value)
          header(ConfigHeader.Platform, context.platform.name.lowercase())
          context.appVersion?.let { header(ConfigHeader.Version, it.value) }
          context.build?.let { header(ConfigHeader.Build, it.value) }
          header(ConfigHeader.Locale, context.locale)
          header(ConfigHeader.Member, context.member.toString())
          tag?.let { header(HttpHeaders.IfNoneMatch, it.value) }
        }
      when (response.status) {
        HttpStatusCode.OK -> {
          val raw = response.bodyAsText()
          val config = RemoteConfig.parse(raw)
          if (config == null) Log.d { "The display config is not a JSON object" }
          config?.let { ConfigFetch.Changed(it, response.headers[HttpHeaders.ETag]?.let(::ConfigTag), raw) }
            ?: ConfigFetch.Failed
        }
        HttpStatusCode.NotModified -> {
          ConfigFetch.NotModified
        }
        else -> {
          Log.d { "The display config was answered with ${response.status.value}" }
          ConfigFetch.Failed
        }
      }
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: Exception) {
      Log.d(failure) { "No display config" }
      ConfigFetch.Failed
    }
}

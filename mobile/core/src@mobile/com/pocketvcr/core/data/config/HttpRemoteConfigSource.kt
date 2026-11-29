package com.pocketvcr.core.data.config

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.ktx.valueOnFailure
import com.pocketvcr.core.model.config.ConfigContext
import com.pocketvcr.core.model.config.RemoteConfig
import com.pocketvcr.core.platform.http.ApiUserAgent
import com.pocketvcr.core.platform.http.apiHttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private val Log = Logger.withTag("HttpRemoteConfigSource")

internal val ConfigTimeout = 10.seconds

// Mirrors `RequestHeader` in `packages/shared`, which the Worker reads.
private object ConfigHeader {
  const val Install = "X-PVCR-Install"
  const val Platform = "X-PVCR-Platform"
  const val Version = "X-PVCR-Version"
  const val Build = "X-PVCR-Build"
  const val Locale = "X-PVCR-Locale"
  const val Member = "X-PVCR-Member"
}

/**
 * Asks the api's `GET /v1/config` (docs/api.md, "Serving"). It sends the install's facts, one header
 * each, and the stored document's ETag, and never retries: the next launch or return asks again. No
 * cookie, cache or logging plugin is installed, and the user agent is a plain name, so nothing else is
 * sent or kept.
 *
 * The client is made on the first fetch and kept for the app's life. [engine] makes its engine,
 * OkHttp on android and Darwin on ios.
 */
internal class HttpRemoteConfigSource(
  private val server: ApiServer,
  timeout: Duration = ConfigTimeout,
  engine: () -> HttpClientEngine,
) : RemoteConfigSource {
  private val client by lazy { apiHttpClient(engine(), connectTimeout = timeout, requestTimeout = timeout) }

  override suspend fun fetch(
    context: ConfigContext,
    tag: ConfigTag?,
  ): FetchOutcome {
    val address = server.address() ?: return FetchOutcome.None
    return valueOnFailure(Log, "No display config", Severity.Debug, onFailure = { FetchOutcome.Failed }) {
      val response =
        client.get("${address.value}/v1/config") {
          header(HttpHeaders.UserAgent, ApiUserAgent)
          header(ConfigHeader.Install, context.installId.value)
          header(ConfigHeader.Platform, context.platform.wire)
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
          config?.let { FetchOutcome.Changed(it, response.headers[HttpHeaders.ETag]?.let(::ConfigTag), raw) }
            ?: FetchOutcome.Failed
        }
        HttpStatusCode.NotModified -> {
          FetchOutcome.NotModified
        }
        else -> {
          Log.d { "The display config was answered with ${response.status.value}" }
          FetchOutcome.Failed
        }
      }
    }
  }
}

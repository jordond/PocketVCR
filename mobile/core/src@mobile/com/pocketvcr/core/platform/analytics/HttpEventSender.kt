package com.pocketvcr.core.platform.analytics

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.ktx.valueOnFailure
import com.pocketvcr.core.model.app.ServerAddress
import com.pocketvcr.core.platform.http.ApiUserAgent
import com.pocketvcr.core.platform.http.apiHttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private val Log = Logger.withTag("HttpEventSender")

private val EventsConnectTimeout = 5.seconds

private val EventsRequestTimeout = 10.seconds

// Mirrors `EventsHeader` and `EventsStored` in `packages/shared/src/analytics-events.ts`.
internal const val EventsHeader = "X-PVCR-Events"
internal const val EventsStored = "stored"

// For a 429 without a readable Retry-After.
private const val DefaultRetryAfterSeconds = 60L

/**
 * Sends one request to `/v1/events` (docs/api.md, "Usage counts"), with no retry: the pipeline decides
 * when the next is made. No cookie, cache or logging plugin is installed and the user agent is a plain
 * name, so nothing else is sent or kept.
 *
 * Counts an answer as the api's only when it carries [EventsHeader]. A captive portal or a proxy answers
 * 200 with a login page, 403 or 404, and none of those may delete what is queued or switch counts off.
 */
internal class HttpEventSender(
  private val serverAddress: suspend () -> ServerAddress?,
  connectTimeout: Duration = EventsConnectTimeout,
  requestTimeout: Duration = EventsRequestTimeout,
  engine: () -> HttpClientEngine,
) : EventSender {
  private val client by lazy { apiHttpClient(engine(), connectTimeout, requestTimeout) }

  // Debug only, as the pipeline's own lines are: a phone with no signal must leave no breadcrumb.
  override suspend fun send(body: String): SendOutcome {
    val address = address() ?: return SendOutcome.Failed("no server")
    return valueOnFailure(
      Log,
      "The usage counts got no answer",
      Severity.Debug,
      onFailure = { SendOutcome.Failed(it::class.simpleName ?: "no answer") },
    ) { answerOf(client.post(address) { json(body) }) }
  }

  override suspend fun erase(install: String): Boolean {
    val address = address() ?: return false
    return valueOnFailure(Log, "The erasure got no answer", Severity.Debug, onFailure = { false }) {
      val response = client.delete(address) { json(erasureBody(install)) }
      response.isOurs && response.status == HttpStatusCode.NoContent
    }
  }

  private suspend fun address(): String? = serverAddress()?.let { "${it.value}/v1/events" }

  private fun HttpRequestBuilder.json(body: String) {
    header(HttpHeaders.UserAgent, ApiUserAgent)
    contentType(ContentType.Application.Json)
    setBody(body)
  }
}

private val HttpResponse.isOurs: Boolean get() = headers[EventsHeader] == EventsStored

private fun answerOf(response: HttpResponse): SendOutcome {
  val status = response.status.value
  if (!response.isOurs) return SendOutcome.Failed("not the api ($status)")
  return when (response.status) {
    HttpStatusCode.NoContent -> {
      SendOutcome.Stored
    }
    HttpStatusCode.BadRequest, HttpStatusCode.PayloadTooLarge -> {
      SendOutcome.Refused
    }
    HttpStatusCode.Gone -> {
      SendOutcome.Retired
    }
    HttpStatusCode.TooManyRequests -> {
      SendOutcome.Wait(
        response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()?.coerceIn(1, MaxRetryAfterSeconds)
          ?: DefaultRetryAfterSeconds,
      )
    }
    else -> {
      SendOutcome.Failed("answered $status")
    }
  }
}

// A day.
private const val MaxRetryAfterSeconds = 86_400L

private fun erasureBody(install: String): String = buildJsonObject { put("install", install) }.toString()

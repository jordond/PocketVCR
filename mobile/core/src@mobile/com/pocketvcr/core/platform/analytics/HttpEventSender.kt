package com.pocketvcr.core.platform.analytics

import com.pocketvcr.core.domain.config.ConfigServer
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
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
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** How long a connection may take. */
internal val EventsConnectTimeout = 5.seconds

/** How long a whole request may take. */
internal val EventsRequestTimeout = 10.seconds

/** Set by hand so the engine's own, which names the operating system's version, is not sent. */
private const val UserAgent = "PocketVCR"

/** `EventsHeader` and `EventsStored` in `packages/shared/src/analytics-events.ts`. */
internal const val EventsHeader = "X-PVCR-Events"
internal const val EventsStored = "stored"

/** How long a 429 without a readable Retry-After holds the queue. */
private const val DefaultRetryAfterSeconds = 60L

/**
 * Sends to the api's `/v1/events` (docs/api.md, "Usage counts"). One request, no retry: the pipeline
 * decides when the next is made. No cookie, cache or logging plugin is installed, and the user agent
 * is a plain name, so nothing else is sent or kept.
 *
 * An answer counts as the api's only when it carries [EventsHeader]. A captive portal or a proxy
 * answers 200 with a login page, 403 or 404 in the api's name, and none of those may delete what is
 * queued or switch the counts off.
 */
internal class HttpEventSender(
  private val server: ConfigServer,
  connectTimeout: Duration = EventsConnectTimeout,
  requestTimeout: Duration = EventsRequestTimeout,
  engine: () -> HttpClientEngine,
) : EventSender {
  private val client by lazy {
    HttpClient(engine()) {
      expectSuccess = false
      install(HttpTimeout) {
        connectTimeoutMillis = connectTimeout.inWholeMilliseconds
        requestTimeoutMillis = requestTimeout.inWholeMilliseconds
        socketTimeoutMillis = requestTimeout.inWholeMilliseconds
      }
    }
  }

  override suspend fun send(body: String): SendAnswer =
    try {
      answerOf(client.post(address()) { json(body) })
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (
      @Suppress("TooGenericExceptionCaught") failure: Exception,
    ) {
      SendAnswer.Failed(failure::class.simpleName ?: "no answer")
    }

  override suspend fun erase(install: String): Boolean =
    try {
      val response = client.delete(address()) { json(erasureBody(install)) }
      response.isOurs && response.status == HttpStatusCode.NoContent
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (
      @Suppress("TooGenericExceptionCaught") _: Exception,
    ) {
      false
    }

  private suspend fun address(): String = "${server.address().value}/v1/events"

  private fun HttpRequestBuilder.json(body: String) {
    header(HttpHeaders.UserAgent, UserAgent)
    contentType(ContentType.Application.Json)
    setBody(body)
  }
}

private val HttpResponse.isOurs: Boolean get() = headers[EventsHeader] == EventsStored

/** The failure table of D289. */
internal fun answerOf(response: HttpResponse): SendAnswer {
  val status = response.status.value
  if (!response.isOurs) return SendAnswer.Failed("not the api ($status)")
  return when (response.status) {
    HttpStatusCode.NoContent -> {
      SendAnswer.Stored
    }
    HttpStatusCode.BadRequest, HttpStatusCode.PayloadTooLarge -> {
      SendAnswer.Refused
    }
    HttpStatusCode.Gone -> {
      SendAnswer.Retired
    }
    HttpStatusCode.TooManyRequests -> {
      SendAnswer.Wait(
        response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()?.coerceIn(1, MaxRetryAfterSeconds)
          ?: DefaultRetryAfterSeconds,
      )
    }
    else -> {
      SendAnswer.Failed("answered $status")
    }
  }
}

/** The longest a Retry-After is believed: a day. */
private const val MaxRetryAfterSeconds = 86_400L

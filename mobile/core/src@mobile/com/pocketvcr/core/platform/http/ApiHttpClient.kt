package com.pocketvcr.core.platform.http

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import kotlin.time.Duration

// Set by hand so the engine's own, which names the OS version, is not sent.
internal const val ApiUserAgent = "PocketVCR"

/**
 * Installs no cookie, cache or logging plugin, so nothing but the request is sent or kept, and a failed
 * status is an answer, not a throw. [connectTimeout] bounds the connection, [requestTimeout] the whole
 * request and each read.
 */
internal fun apiHttpClient(
  engine: HttpClientEngine,
  connectTimeout: Duration,
  requestTimeout: Duration,
): HttpClient =
  HttpClient(engine) {
    expectSuccess = false
    install(HttpTimeout) {
      connectTimeoutMillis = connectTimeout.inWholeMilliseconds
      requestTimeoutMillis = requestTimeout.inWholeMilliseconds
      socketTimeoutMillis = requestTimeout.inWholeMilliseconds
    }
  }

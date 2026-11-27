package com.pocketvcr.core.platform.analytics

/** The server's answer to a batch, as the failure table of D289 reads it. */
internal sealed interface SendAnswer {
  /** `204` with the header: stored. The segment is deleted. */
  data object Stored : SendAnswer

  /** `400` or `413` with the header: it will never be accepted, so the segment is dropped. */
  data object Refused : SendAnswer

  /** `410` with the header: the route was retired on purpose. Nothing more is sent until the next launch. */
  data object Retired : SendAnswer

  /** `429` with the header: kept, and nothing is sent for [seconds]. */
  data class Wait(
    val seconds: Long,
  ) : SendAnswer

  /**
   * Anything else: an answer without the header, whatever its status, a 5xx, a timeout, no network.
   * It did not come from the api, or the api could not say, so the segment is kept.
   */
  data class Failed(
    val reason: String,
  ) : SendAnswer
}

/** Sends a batch to `POST /v1/events`, and an erasure to `DELETE /v1/events`. It never throws but to cancel. */
internal interface EventSender {
  suspend fun send(body: String): SendAnswer

  /** True when the server answered that it erased the rows of [install]. */
  suspend fun erase(install: String): Boolean
}

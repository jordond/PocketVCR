package com.pocketvcr.core.platform.analytics

internal sealed interface SendOutcome {
  /**
   * `204` with the header. The segment is deleted.
   */
  data object Stored : SendOutcome

  /**
   * `400` or `413` with the header: never accepted, so the segment is dropped.
   */
  data object Refused : SendOutcome

  /**
   * `410` with the header. Nothing more is sent until the next launch.
   */
  data object Retired : SendOutcome

  /**
   * `429` with the header: kept, and nothing is sent for [seconds].
   */
  data class Wait(
    val seconds: Long,
  ) : SendOutcome

  /**
   * A 5xx, a timeout, no network, or any answer without the header. The segment is kept.
   */
  data class Failed(
    val reason: String,
  ) : SendOutcome
}

/**
 * Never throws but to cancel.
 */
internal interface EventSender {
  suspend fun send(body: String): SendOutcome

  suspend fun erase(install: String): Boolean
}

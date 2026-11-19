package com.pocketvcr.core.ktx

import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException

/**
 * Runs [block] and gives null for a failure, which is logged with [message]. Cancellation is not a
 * failure: it is thrown on, so a cancelled caller stops.
 */
inline fun <T> nullOnFailure(
  log: Logger,
  message: String,
  block: () -> T,
): T? =
  try {
    block()
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (failure: Exception) {
    log.w(failure) { message }
    null
  }

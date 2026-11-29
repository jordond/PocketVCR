package com.pocketvcr.core.ktx

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import kotlinx.coroutines.CancellationException

/**
 * Runs [block] and gives null for a failure, which is logged with [message] at [severity]. Cancellation is not a
 * failure: it is thrown on, so a cancelled caller stops.
 */
internal inline fun <T> nullOnFailure(
  log: Logger,
  message: String,
  severity: Severity = Severity.Warn,
  block: () -> T,
): T? = valueOnFailure(log, message, severity, onFailure = { null }, block)

/**
 * Runs [block] and gives what [onFailure] makes of a failure, which is logged with [message] at [severity].
 * Use it over [nullOnFailure] where a failure is a value of its own, such as a failed outcome. Cancellation is
 * thrown on.
 */
internal inline fun <T> valueOnFailure(
  log: Logger,
  message: String,
  severity: Severity = Severity.Warn,
  onFailure: (Exception) -> T,
  block: () -> T,
): T =
  try {
    block()
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (failure: Exception) {
    log.log(severity, log.tag, failure, message)
    onFailure(failure)
  }

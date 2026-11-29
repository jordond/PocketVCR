package com.pocketvcr.core.ktx

import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Launches [block] so that a failure of it does not escape the scope: it is logged as an error with
 * [message], so it is reported as a crash would have been, and then [onFailure] runs, which is where a Model
 * turns it into state or an event. [message] names what failed, never a file name, label, path or asset id.
 * Cancellation is not a failure: it is thrown on, so a cancelled job stops.
 */
internal fun CoroutineScope.launchReporting(
  log: Logger,
  message: String,
  onFailure: () -> Unit = {},
  block: suspend CoroutineScope.() -> Unit,
): Job =
  launch {
    try {
      block()
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: Exception) {
      log.e(failure) { message }
      onFailure()
    }
  }

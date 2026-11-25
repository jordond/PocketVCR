package com.pocketvcr.core.domain.crash

import co.touchlab.kermit.Severity

/** What a Kermit line becomes in a report. */
enum class LogRoute {
  /** Too chatty to keep. */
  Drop,

  /** Kept as one of the recent lines sent with the next report. */
  Breadcrumb,

  /** Sent as a report of its own, with its exception. */
  Event,
}

/** Info and warnings are kept as recent lines; an error with an exception is reported. */
fun logRoute(
  severity: Severity,
  hasThrowable: Boolean,
): LogRoute =
  when (severity) {
    Severity.Verbose, Severity.Debug -> LogRoute.Drop
    Severity.Info, Severity.Warn -> LogRoute.Breadcrumb
    Severity.Error, Severity.Assert -> if (hasThrowable) LogRoute.Event else LogRoute.Breadcrumb
  }

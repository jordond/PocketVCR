package com.pocketvcr.core.model.crash

import co.touchlab.kermit.Severity

internal enum class LogDestination {
  Drop,

  Breadcrumb,

  Event,
}

internal fun logDestination(
  severity: Severity,
  hasThrowable: Boolean,
): LogDestination =
  when (severity) {
    Severity.Verbose, Severity.Debug -> LogDestination.Drop
    Severity.Info, Severity.Warn -> LogDestination.Breadcrumb
    Severity.Error, Severity.Assert -> if (hasThrowable) LogDestination.Event else LogDestination.Breadcrumb
  }

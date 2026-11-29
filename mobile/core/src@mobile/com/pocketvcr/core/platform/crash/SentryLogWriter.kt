package com.pocketvcr.core.platform.crash

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Severity
import com.pocketvcr.core.model.crash.LogDestination
import com.pocketvcr.core.model.crash.logDestination
import io.sentry.kotlin.multiplatform.Sentry
import io.sentry.kotlin.multiplatform.SentryLevel
import io.sentry.kotlin.multiplatform.protocol.Breadcrumb

/**
 * Keeps the app's Kermit lines as the next report's recent lines and reports an error carrying an
 * exception. Kermit's own writers stay for logcat and the Xcode console. The options' breadcrumb hook
 * takes paths out of each line on its way to Sentry.
 */
internal object SentryLogWriter : LogWriter() {
  override fun log(
    severity: Severity,
    message: String,
    tag: String,
    throwable: Throwable?,
  ) {
    val destination = logDestination(severity, hasThrowable = throwable != null)
    if (destination == LogDestination.Drop) return
    Sentry.addBreadcrumb(breadcrumb(severity, message, tag))
    if (destination == LogDestination.Event && throwable != null) {
      Sentry.captureException(throwable) { scope -> scope.setTag("log.tag", tag) }
    }
  }

  private fun breadcrumb(
    severity: Severity,
    message: String,
    tag: String,
  ) = Breadcrumb(level = severity.level, type = "default", category = tag, message = message)

  private val Severity.level: SentryLevel
    get() =
      when (this) {
        Severity.Verbose, Severity.Debug -> SentryLevel.DEBUG
        Severity.Info -> SentryLevel.INFO
        Severity.Warn -> SentryLevel.WARNING
        Severity.Error -> SentryLevel.ERROR
        Severity.Assert -> SentryLevel.FATAL
      }
}

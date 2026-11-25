package com.pocketvcr.core.platform.crash

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Severity
import com.pocketvcr.core.domain.crash.LogRoute
import com.pocketvcr.core.domain.crash.logRoute
import io.sentry.kotlin.multiplatform.Sentry
import io.sentry.kotlin.multiplatform.SentryLevel
import io.sentry.kotlin.multiplatform.protocol.Breadcrumb

/**
 * Keeps the app's Kermit lines as the recent lines of the next report, and reports an error that
 * carries an exception. Kermit's own writers stay in place for logcat and the Xcode console. Paths
 * are taken out of each line on its way to Sentry, by the options' breadcrumb hook.
 */
internal object SentryLogWriter : LogWriter() {
  override fun log(
    severity: Severity,
    message: String,
    tag: String,
    throwable: Throwable?,
  ) {
    val route = logRoute(severity, hasThrowable = throwable != null)
    if (route == LogRoute.Drop) return
    Sentry.addBreadcrumb(breadcrumb(severity, message, tag))
    if (route == LogRoute.Event && throwable != null) {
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

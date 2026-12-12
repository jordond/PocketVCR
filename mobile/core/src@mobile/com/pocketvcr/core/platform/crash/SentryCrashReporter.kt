package com.pocketvcr.core.platform.crash

import co.touchlab.kermit.Logger
import com.pocketvcr.core.model.crash.CrashConfig
import com.pocketvcr.core.model.crash.MediaFailure
import com.pocketvcr.core.model.store.AppUserId
import io.sentry.kotlin.multiplatform.Sentry
import io.sentry.kotlin.multiplatform.SentryLevel
import io.sentry.kotlin.multiplatform.protocol.SentryId
import io.sentry.kotlin.multiplatform.protocol.User
import io.sentry.kotlin.multiplatform.protocol.UserFeedback
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

internal actual fun platformCrashReporter(): CrashReporter = SentryCrashReporter

private const val MediaContext = "media"

private const val ReportTag = "report"

private const val UserReport = "user"

private const val UserReportNote = "Sent from the dialog for a video that can't be played."

internal const val MaxBreadcrumbs = 100

/**
 * Set per platform SDK: sentry-kmp copies only some fields back, so common options cannot let [ReportScrub] edit a message.
 */
internal expect fun startSentry(config: CrashConfig)

@OptIn(ExperimentalAtomicApi::class)
internal object SentryCrashReporter : CrashReporter {
  private val started = AtomicBoolean(false)

  override fun start(config: CrashConfig) {
    if (!started.compareAndSet(expectedValue = false, newValue = true)) return
    startSentry(config)
    if (config.reportOnly) return
    applyUser(user.load())
    Logger.addLogWriter(SentryLogWriter)
  }

  override fun stop() {
    if (!started.compareAndSet(expectedValue = true, newValue = false)) return
    Logger.setLogWriters(Logger.config.logWriterList - SentryLogWriter)
    Sentry.close()
  }

  // Kept for a start that comes later, when the switch is turned back on.
  private val user = AtomicReference<AppUserId?>(null)

  override fun setUser(id: AppUserId?) {
    user.store(id)
    if (started.load()) applyUser(id)
  }

  private fun applyUser(id: AppUserId?) = Sentry.setUser(id?.let { User(id = it.value) })

  override fun captureFailure(failure: MediaFailure) {
    if (!started.load()) return
    capture(failure.toEvent())
  }

  override fun captureReport(failure: MediaFailure) {
    if (!started.load()) return
    val event = failure.toEvent()
    val id = capture(event.copy(tags = event.tags + (ReportTag to UserReport)))
    Sentry.captureUserFeedback(UserFeedback(id).apply { comments = UserReportNote })
  }

  private fun capture(event: FailureEvent): SentryId =
    Sentry.captureMessage(event.message) { scope ->
      scope.level = SentryLevel.ERROR
      event.tags.forEach { (key, value) -> scope.setTag(key, value) }
      if (event.context.isNotEmpty()) scope.setContext(MediaContext, event.context)
    }

  override fun sendTest() {
    if (!started.load()) return
    Sentry.captureMessage("Test event from the internal settings")
  }
}

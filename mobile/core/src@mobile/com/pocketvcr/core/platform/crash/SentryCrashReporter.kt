package com.pocketvcr.core.platform.crash

import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.crash.CrashConfig
import com.pocketvcr.core.domain.crash.CrashReporter
import com.pocketvcr.core.domain.crash.MediaFailure
import com.pocketvcr.core.domain.crash.toEvent
import com.pocketvcr.core.domain.store.AppUserId
import io.sentry.kotlin.multiplatform.Sentry
import io.sentry.kotlin.multiplatform.SentryLevel
import io.sentry.kotlin.multiplatform.protocol.User
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

internal actual fun platformCrashReporter(): CrashReporter = SentryCrashReporter

/** The context a failure's detail from filmstrip is shown under. */
private const val MediaContext = "media"

/** The most recent lines kept with a report. */
internal const val MaxBreadcrumbs = 100

/**
 * Starts Sentry with options set on each platform's own SDK. The common options can't change an
 * exception's message on its way out (sentry-kmp copies only some fields back), and [Scrub] has to.
 */
internal expect fun startSentry(config: CrashConfig)

@OptIn(ExperimentalAtomicApi::class)
internal object SentryCrashReporter : CrashReporter {
  private val started = AtomicBoolean(false)

  override fun start(config: CrashConfig) {
    if (!started.compareAndSet(expectedValue = false, newValue = true)) return
    startSentry(config)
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
    val event = failure.toEvent()
    Sentry.captureMessage(event.message) { scope ->
      scope.level = SentryLevel.ERROR
      event.tags.forEach { (key, value) -> scope.setTag(key, value) }
      if (event.context.isNotEmpty()) scope.setContext(MediaContext, event.context)
    }
  }

  override fun sendTest() {
    if (!started.load()) return
    Sentry.captureMessage("Test event from the internal settings")
  }
}

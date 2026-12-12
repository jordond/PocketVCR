package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.model.crash.CrashConfig
import com.pocketvcr.core.model.crash.ReportScrub
import com.pocketvcr.core.platform.app.AppContext
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid
import io.sentry.android.core.SentryAndroidOptions

// SentryAndroid directly, with the context App Startup gave: sentry-kmp's own init waits for a
// content provider that runs after App Startup's, and does nothing until it has.
internal actual fun startSentry(config: CrashConfig) =
  SentryAndroid.init(AppContext.context) { options: SentryAndroidOptions ->
    options.dsn = config.dsn
    options.release = config.release
    options.environment = config.environment.wire
    // sendDefaultPii is off by default, and its setter is deprecated in sentry-java 8.
    options.isAttachScreenshot = false
    options.isAttachViewHierarchy = false
    options.maxBreadcrumbs = MaxBreadcrumbs
    if (config.reportOnly) {
      options.isEnableUncaughtExceptionHandler = false
      options.isAnrEnabled = false
      options.isEnableNdk = false
      options.isEnableAutoSessionTracking = false
      options.isEnableActivityLifecycleBreadcrumbs = false
      options.isEnableAppLifecycleBreadcrumbs = false
      options.isEnableSystemEventBreadcrumbs = false
      options.isEnableAppComponentBreadcrumbs = false
      options.isEnableUserInteractionBreadcrumbs = false
      options.isEnableNetworkEventBreadcrumbs = false
      options.maxBreadcrumbs = 0
    }
    options.beforeSend =
      SentryOptions.BeforeSendCallback { event, _ ->
        event.message?.let { message ->
          message.formatted = message.formatted?.let(ReportScrub::text)
          message.message = message.message?.let(ReportScrub::text)
        }
        event.exceptions?.forEach { exception -> exception.value = exception.value?.let(ReportScrub::text) }
        event.tags?.let(::mediaFingerprint)?.let { event.fingerprints = it }
        event
      }
    options.beforeBreadcrumb =
      SentryOptions.BeforeBreadcrumbCallback { breadcrumb, _ ->
        breadcrumb.message = breadcrumb.message?.let(ReportScrub::text)
        breadcrumb
      }
  }

package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.domain.crash.CrashConfig
import com.pocketvcr.core.domain.crash.Scrub
import com.pocketvcr.core.domain.crash.mediaFingerprint
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid
import io.sentry.android.core.SentryAndroidOptions

// SentryAndroid directly, with the context App Startup gave: sentry-kmp's own init waits for a
// content provider that runs after App Startup's, and does nothing until it has.
internal actual fun startSentry(config: CrashConfig) =
  SentryAndroid.init(checkNotNull(crashContext)) { options: SentryAndroidOptions ->
    options.dsn = config.dsn
    options.release = config.release
    options.environment = config.environment.wireName
    // sendDefaultPii is off by default, and its setter is deprecated in sentry-java 8.
    options.isAttachScreenshot = false
    options.isAttachViewHierarchy = false
    options.maxBreadcrumbs = MaxBreadcrumbs
    options.beforeSend =
      SentryOptions.BeforeSendCallback { event, _ ->
        event.message?.let { message ->
          message.formatted = message.formatted?.let(Scrub::text)
          message.message = message.message?.let(Scrub::text)
        }
        event.exceptions?.forEach { exception -> exception.value = exception.value?.let(Scrub::text) }
        event.tags?.let(::mediaFingerprint)?.let { event.fingerprints = it }
        event
      }
    options.beforeBreadcrumb =
      SentryOptions.BeforeBreadcrumbCallback { breadcrumb, _ ->
        breadcrumb.message = breadcrumb.message?.let(Scrub::text)
        breadcrumb
      }
  }

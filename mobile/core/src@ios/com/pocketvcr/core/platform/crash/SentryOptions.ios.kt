@file:OptIn(ExperimentalForeignApi::class)

package com.pocketvcr.core.platform.crash

import cocoapods.Sentry.SentryBreadcrumb
import cocoapods.Sentry.SentryEvent
import cocoapods.Sentry.SentryException
import cocoapods.Sentry.SentryMessage
import com.pocketvcr.core.domain.crash.CrashConfig
import com.pocketvcr.core.domain.crash.Scrub
import com.pocketvcr.core.domain.crash.mediaFingerprint
import io.sentry.kotlin.multiplatform.Sentry
import kotlinx.cinterop.ExperimentalForeignApi

internal actual fun startSentry(config: CrashConfig) =
  Sentry.initWithPlatformOptions { options ->
    options.setDsn(config.dsn)
    options.setReleaseName(config.release)
    options.setEnvironment(config.environment.wireName)
    options.setSendDefaultPii(false)
    options.setAttachScreenshot(false)
    options.setAttachViewHierarchy(false)
    options.setMaxBreadcrumbs(MaxBreadcrumbs.toULong())
    // A failed request would carry its address, and request breadcrumbs add nothing a report needs.
    options.setEnableCaptureFailedRequests(false)
    options.setEnableNetworkBreadcrumbs(false)
    options.setBeforeSend { event -> event?.also(::scrub) }
    options.setBeforeBreadcrumb { breadcrumb -> breadcrumb?.also(::scrub) }
  }

private fun scrub(event: SentryEvent) {
  event.message()?.formatted()?.let { event.setMessage(SentryMessage(Scrub.text(it))) }
  event.exceptions()?.filterIsInstance<SentryException>()?.forEach { exception ->
    exception.value()?.let { exception.setValue(Scrub.text(it)) }
  }
  val tags = event.tags()?.entries?.associate { (key, value) -> key.toString() to value.toString() }
  tags?.let(::mediaFingerprint)?.let { event.setFingerprint(it) }
}

private fun scrub(breadcrumb: SentryBreadcrumb) {
  breadcrumb.message()?.let { breadcrumb.setMessage(Scrub.text(it)) }
}

package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.model.crash.CrashConfig
import com.pocketvcr.core.model.crash.MediaFailure
import com.pocketvcr.core.model.store.AppUserId

internal class FakeCrashReporter : CrashReporter {
  val failures = mutableListOf<MediaFailure>()
  val reports = mutableListOf<MediaFailure>()

  override fun start(config: CrashConfig) = Unit

  override fun stop() = Unit

  override fun setUser(id: AppUserId?) = Unit

  override fun captureFailure(failure: MediaFailure) {
    failures += failure
  }

  override fun captureReport(failure: MediaFailure) {
    reports += failure
  }

  override fun sendTest() = Unit
}

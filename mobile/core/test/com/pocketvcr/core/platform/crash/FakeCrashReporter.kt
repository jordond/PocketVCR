package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.domain.crash.CrashConfig
import com.pocketvcr.core.domain.crash.CrashReporter
import com.pocketvcr.core.domain.crash.MediaFailure
import com.pocketvcr.core.domain.store.AppUserId

class FakeCrashReporter : CrashReporter {
  val failures = mutableListOf<MediaFailure>()

  override fun start(config: CrashConfig) = Unit

  override fun stop() = Unit

  override fun setUser(id: AppUserId?) = Unit

  override fun captureFailure(failure: MediaFailure) {
    failures += failure
  }

  override fun sendTest() = Unit
}

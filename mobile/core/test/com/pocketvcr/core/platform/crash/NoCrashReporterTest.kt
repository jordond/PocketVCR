package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.domain.crash.CrashConfig
import com.pocketvcr.core.domain.crash.CrashEnvironment
import com.pocketvcr.core.domain.crash.FailureTrigger
import com.pocketvcr.core.domain.crash.MediaFailure
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.store.AppUserId
import kotlin.test.Test

class NoCrashReporterTest {
  @Test
  fun everyCall_doesNothing() {
    NoCrashReporter.start(CrashConfig("https://key@example.invalid/1", "com.pocketvcr@1", CrashEnvironment.Debug))
    NoCrashReporter.setUser(AppUserId("a"))
    NoCrashReporter.captureFailure(MediaFailure(MediaError.Busy, FailureTrigger.Export))
    NoCrashReporter.stop()
  }
}

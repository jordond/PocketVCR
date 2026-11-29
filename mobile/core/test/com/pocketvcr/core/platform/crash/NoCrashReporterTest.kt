package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.model.crash.CrashConfig
import com.pocketvcr.core.model.crash.CrashEnvironment
import com.pocketvcr.core.model.crash.FailureTrigger
import com.pocketvcr.core.model.crash.MediaFailure
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.store.AppUserId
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

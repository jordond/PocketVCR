package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.model.crash.MediaFailure
import com.pocketvcr.core.model.crash.with

internal class DetailedCrashReporter(
  private val reporter: CrashReporter,
  private val details: FailureDetails,
) : CrashReporter by reporter {
  override fun captureFailure(failure: MediaFailure) =
    reporter.captureFailure(failure.with(details.take(failure.trigger)))
}

package com.pocketvcr.core.domain.crash

import com.pocketvcr.core.model.crash.FailureTrigger
import com.pocketvcr.core.model.crash.MediaFailure
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.platform.crash.CrashReporter

/**
 * Reports a failure the app handled, unless it is not a fault: the app went to the background
 * ([MediaError.Interrupted]) or another export was running ([MediaError.Busy]).
 */
internal fun CrashReporter.reportFailure(
  error: MediaError,
  trigger: FailureTrigger,
) {
  if (error.isFault) captureFailure(MediaFailure(error, trigger))
}

internal val MediaError.isFault: Boolean
  get() = this != MediaError.Interrupted && this != MediaError.Busy

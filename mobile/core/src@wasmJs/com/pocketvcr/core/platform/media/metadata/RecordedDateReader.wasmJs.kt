package com.pocketvcr.core.platform.media.metadata

import kotlinx.coroutines.CoroutineDispatcher

internal actual fun platformRecordedDateReader(io: CoroutineDispatcher): RecordedDateReader =
  RecordedDateReader {
    null
  }

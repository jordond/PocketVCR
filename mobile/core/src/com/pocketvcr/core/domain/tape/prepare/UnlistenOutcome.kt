package com.pocketvcr.core.domain.tape.prepare

internal enum class UnlistenOutcome {
  Others,

  /**
   * The last asker whose cover it was made under left, so it goes on under the queue's.
   */
  ToTheQueue,

  /**
   * Closes the batch.
   */
  Nobody,
}

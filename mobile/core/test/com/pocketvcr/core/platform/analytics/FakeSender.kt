package com.pocketvcr.core.platform.analytics

import kotlinx.coroutines.CompletableDeferred

/**
 * Answers [SendOutcome.Stored] once [answers] run out.
 */
internal class FakeSender(
  vararg answers: SendOutcome,
) : EventSender {
  val answers = ArrayDeque(answers.toList())
  val bodies = mutableListOf<String>()
  val erased = mutableListOf<String>()
  var eraseSucceeds = true

  /**
   * A request waits for it. Null answers at once.
   */
  var gate: CompletableDeferred<Unit>? = null

  var cancelled = 0

  override suspend fun send(body: String): SendOutcome {
    bodies += body
    try {
      gate?.await()
    } catch (cancelled: kotlin.coroutines.cancellation.CancellationException) {
      this.cancelled += 1
      throw cancelled
    }
    return answers.removeFirstOrNull() ?: SendOutcome.Stored
  }

  override suspend fun erase(install: String): Boolean {
    erased += install
    return eraseSucceeds
  }
}

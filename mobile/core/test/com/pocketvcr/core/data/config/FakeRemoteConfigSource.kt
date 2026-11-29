package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.config.ConfigContext
import kotlinx.coroutines.CompletableDeferred

internal class FakeRemoteConfigSource(
  var answer: FetchOutcome = FetchOutcome.Failed,
) : RemoteConfigSource {
  val asked = mutableListOf<ConfigContext>()

  val tags = mutableListOf<ConfigTag?>()

  var failure: Exception? = null

  /**
   * Holds a fetch under way until a test completes it. Null answers at once.
   */
  var gate: CompletableDeferred<Unit>? = null

  override suspend fun fetch(
    context: ConfigContext,
    tag: ConfigTag?,
  ): FetchOutcome {
    asked += context
    tags += tag
    // Taken now, so a request that is held answers what it would have when it was made.
    val answer = answer
    gate?.await()
    failure?.let { throw it }
    return answer
  }
}

package com.pocketvcr.feature.library.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The things that were done and can still be undone, which a screen offers in a message. An offer
 * ends when it is taken up, when the message closes, or when the screen is left, and then [close]
 * deletes what was kept for it. [close] runs on [appScope], since a screen that is left no longer
 * has a scope of its own to run it on.
 */
internal class UndoOffers<T : Any>(
  private val appScope: CoroutineScope,
  private val close: suspend (T) -> Unit,
) {
  private val open = mutableSetOf<T>()

  fun offer(item: T) {
    open += item
  }

  /** True when [item] was on offer, which the caller then ends by taking it up or by [close]. */
  fun end(item: T): Boolean = open.remove(item)

  /** Ends every offer that is open. */
  fun closeAll() {
    val ended = open.toList()
    open.clear()
    ended.forEach { item -> appScope.launch { close(item) } }
  }
}

package com.pocketvcr.core.domain.tape.shelf

import co.touchlab.kermit.Logger
import com.pocketvcr.core.ktx.nullOnFailure
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val Log = Logger.withTag("UndoOffers")

/**
 * Holds what was done and can still be undone, which a screen offers in a message. An offer ends when it is taken up,
 * when the message closes, or when the screen is left, and then [close] deletes what was kept for it. [close] runs on
 * [appScope], since a screen that is left no longer has a scope of its own to run it on.
 */
internal class UndoOffers<T : Any>(
  private val appScope: CoroutineScope,
  private val close: suspend (T) -> Unit,
) {
  private val open = mutableSetOf<T>()
  private var closed = false

  /**
   * Offers [item], and gives true. Once [closeAll] has run nothing is offered any more: an item offered then, such as a
   * put-back that failed after the holder left, is closed at once, as [closeAll] closes the rest, and this gives false.
   */
  fun offer(item: T): Boolean {
    if (closed) {
      closeEach(listOf(item))
      return false
    }
    open += item
    return true
  }

  operator fun contains(item: T): Boolean = item in open

  /**
   * True when [item] was on offer, which the caller then ends by taking it up or by [close].
   */
  fun end(item: T): Boolean = open.remove(item)

  /**
   * Ends every open offer, and every one made from now on: the holder is gone for good, so nothing could take one up.
   */
  fun closeAll() {
    closed = true
    closeOpen()
  }

  /**
   * Ends every open offer, as [closeAll] does, and unlike it goes on taking new ones, for a holder that is still there
   * when the shelf is cleared.
   */
  fun closeOpen() {
    val ended = open.toList()
    open.clear()
    closeEach(ended)
  }

  // On the app's scope, where nothing would catch a failure. What it leaves is swept at the next launch.
  private fun closeEach(ended: List<T>) {
    ended.forEach { item ->
      appScope.launch { nullOnFailure(Log, "Could not delete what an ended undo offer kept") { close(item) } }
    }
  }
}

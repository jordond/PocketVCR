package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.ui.contents.ContentsEntry
import com.pocketvcr.ui.contents.moved
import kotlin.math.abs

/**
 * Reports the new place only on drop.
 */
@Stable
internal class ContentsReordering {
  /**
   * Holds the rows as shown while one is held, and until the stored order has caught up with a drop.
   */
  var held by mutableStateOf<List<ContentsEntry>?>(null)
    private set

  var lifted by mutableStateOf<PartId?>(null)
    private set

  /**
   * Measures in pixels from the place the lifted row holds in the list.
   */
  var pull by mutableFloatStateOf(0f)
    private set

  private val heights = mutableMapOf<PartId, Int>()
  private var places = 0
  private var from = -1

  fun measured(
    id: PartId,
    height: Int,
  ) {
    heights[id] = height
  }

  /**
   * Lifts a row. [places] counts the rows on the tape's order, which can be passed.
   */
  fun lift(
    id: PartId,
    rows: List<ContentsEntry>,
    places: Int,
  ) {
    val shown = held ?: rows
    this.places = places
    from = shown.indexOfFirst { it.id == id }
    held = shown
    lifted = id
    pull = 0f
  }

  fun drag(by: Float) {
    val id = lifted ?: return
    var order = held ?: return
    pull += by
    var at = order.indexOfFirst { it.id == id }
    while (true) {
      val next = at + if (pull > 0f) 1 else -1
      val over = next.takeIf { it in 0 until minOf(places, order.size) }?.let { heights[order[it].id] } ?: break
      if (abs(pull) <= over / 2f) break
      order = order.moved(at, next)
      pull -= if (next > at) over else -over
      at = next
    }
    held = order
  }

  /**
   * Gives the place the row was dropped at, or null when it did not leave its own.
   */
  fun drop(): Int? {
    val id = lifted ?: return null
    val to = held?.indexOfFirst { it.id == id } ?: return null
    lifted = null
    pull = 0f
    return to.takeIf { it != from }
  }

  fun cancel() {
    lifted = null
    pull = 0f
    held = null
  }

  fun settled() {
    if (lifted == null) held = null
  }
}

package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.model.tape.PartId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update

/**
 * Tracks the parts whose work was stopped and that no batch holds, by when they are taken up again. What is held until
 * the app next comes to the front or the user asks is not here: the cover's Cancel, or a stop that only repeats, leaves
 * such a part an entry in the queue, which says so.
 */
internal class PrepareStops {
  private val atOnce = MutableStateFlow(emptySet<PartId>())
  private val byAsking = MutableStateFlow(emptySet<PartId>())
  private val nextFront = MutableStateFlow(emptySet<PartId>())
  private val stoppedOnce = MutableStateFlow(emptySet<PartId>())

  val takenUpInFront: Set<PartId>
    get() = atOnce.value

  val takenUpAnywhere: Set<PartId>
    get() = byAsking.value

  val untilNextFront: Set<PartId>
    get() = nextFront.value

  /**
   * Records that the system stopped the work on [parts]. They are taken up at once the first time. A part stopped again
   * with nothing made ready since is given back, to be held by an entry in the queue, so a stop that repeats does not
   * start the same work over and over.
   */
  fun bySystem(parts: Collection<PartId>): Set<PartId> {
    val before = stoppedOnce.getAndUpdate { it + parts }
    val (again, first) = parts.partition { it in before }
    atOnce.update { it + first }
    return again.toSet()
  }

  fun unreachable(part: PartId) = nextFront.update { it + part }

  /**
   * The user asked for [parts], or an entry that held them was let go.
   */
  fun asked(parts: Collection<PartId>) {
    stoppedOnce.update { it - parts.toSet() }
    byAsking.update { it + parts }
  }

  fun arrived(held: Collection<PartId>) {
    stoppedOnce.value = emptySet()
    val waited = nextFront.getAndUpdate { emptySet() }
    atOnce.update { it + waited + held }
  }

  /**
   * Records that a video was made ready, so the next stop is not one that only repeats. That holds for every part, not
   * only its batch's, since a stop by the system stops every batch, also the ones that only waited behind the one that
   * got somewhere.
   */
  fun progressed() {
    stoppedOnce.value = emptySet()
  }

  fun takenUp(parts: Set<PartId>) {
    atOnce.update { it - parts }
    byAsking.update { it - parts }
  }

  fun keepOnly(onShelf: Set<PartId>) {
    atOnce.update { it intersect onShelf }
    byAsking.update { it intersect onShelf }
    nextFront.update { it intersect onShelf }
    stoppedOnce.update { it intersect onShelf }
  }
}

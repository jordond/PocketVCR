package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.domain.tape.PartId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update

/**
 * The parts whose work was stopped and that no batch holds, by when they are taken up again.
 * What is held until the app next comes to the front or the user asks is not here: the cover's
 * Cancel, or a stop that only repeats, leaves such a part an entry in the queue, which says so.
 */
internal class PrepareStops {
  private val atOnce = MutableStateFlow(emptySet<PartId>())
  private val byAsking = MutableStateFlow(emptySet<PartId>())
  private val nextFront = MutableStateFlow(emptySet<PartId>())
  private val stoppedOnce = MutableStateFlow(emptySet<PartId>())

  /** The parts that are taken up as soon as the app is in front. */
  val toTakeUp: Set<PartId>
    get() = atOnce.value

  /** The parts the user asked for, which are taken up wherever the app is. */
  val askedFor: Set<PartId>
    get() = byAsking.value

  /** The parts that wait for the next time the app comes to the front. */
  val untilNextFront: Set<PartId>
    get() = nextFront.value

  /**
   * The system stopped the work on [parts]. They are taken up at once the first time. A part that
   * is stopped again with nothing made ready since is given back, to be held by an entry in the
   * queue, so a stop that repeats does not start the same work over and over.
   */
  fun bySystem(parts: Collection<PartId>): Set<PartId> {
    val before = stoppedOnce.getAndUpdate { it + parts }
    val (again, first) = parts.partition { it in before }
    atOnce.update { it + first }
    return again.toSet()
  }

  /** [part] cannot be reached now, so it is left until the app next comes to the front. */
  fun unreachable(part: PartId) = nextFront.update { it + part }

  /** The user asked for [parts], or put what an entry held back in the queue's hands. */
  fun asked(parts: Collection<PartId>) {
    stoppedOnce.update { it - parts.toSet() }
    byAsking.update { it + parts }
  }

  /** The app came to the front, which takes up everything that waited for it, and [held] with it. */
  fun arrived(held: Collection<PartId>) {
    stoppedOnce.value = emptySet()
    val waited = nextFront.getAndUpdate { emptySet() }
    atOnce.update { it + waited + held }
  }

  /**
   * A video was made ready, so the next stop is not one that only repeats. That is so for every
   * part and not only the ones of its batch, since a stop by the system stops every batch, also
   * the ones that only waited behind the one that got somewhere.
   */
  fun progressed() {
    stoppedOnce.value = emptySet()
  }

  /** [parts] were looked at and queued where they needed it. */
  fun takenUp(parts: Set<PartId>) {
    atOnce.update { it - parts }
    byAsking.update { it - parts }
  }

  /** Only a part that is on a tape waits. */
  fun keepOnly(onShelf: Set<PartId>) {
    atOnce.update { it intersect onShelf }
    byAsking.update { it intersect onShelf }
    nextFront.update { it intersect onShelf }
    stoppedOnce.update { it intersect onShelf }
  }
}

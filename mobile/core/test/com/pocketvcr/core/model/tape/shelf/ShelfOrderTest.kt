package com.pocketvcr.core.model.tape.shelf

import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

private fun at(second: Long) = Instant.fromEpochSeconds(1_700_000_000 + second)

private fun tape(
  id: String,
  added: Long,
  name: String? = null,
  played: Long? = null,
) = tape(
  VideoRef.File(id),
  id = id,
  name = name,
  addedAt = at(added),
  lastPlayedAt = played?.let(::at),
)

private fun List<Tape>.ids() = map { it.id.value }

class ShelfOrderTest {
  @Test
  fun sortedFor_recentlyPlayed_putsTheLatestPlayOrAddFirst() {
    val tapes = listOf(tape("a", 1, played = 50), tape("b", 2), tape("c", 3, played = 60))

    assertEquals(listOf("c", "a", "b"), tapes.sortedFor(ShelfOrder.RecentlyPlayed).ids())
  }

  @Test
  fun sortedFor_recentlyPlayed_treatsAnUnplayedTapeByWhenItWasAdded() {
    val tapes = listOf(tape("played", 1, played = 10), tape("fresh", 20))

    assertEquals(listOf("fresh", "played"), tapes.sortedFor(ShelfOrder.RecentlyPlayed).ids())
  }

  @Test
  fun sortedFor_dateShot_putsTheNewestAddedFirst() {
    val tapes = listOf(tape("a", 1, played = 99), tape("b", 3), tape("c", 2))

    assertEquals(listOf("b", "c", "a"), tapes.sortedFor(ShelfOrder.DateShot).ids())
  }

  @Test
  fun sortedFor_name_ordersNamedTapesIgnoringCase() {
    val tapes = listOf(tape("a", 1, name = "beach"), tape("b", 2, name = "Alps"), tape("c", 3, name = "cabin"))

    assertEquals(listOf("b", "a", "c"), tapes.sortedFor(ShelfOrder.Name).ids())
  }

  @Test
  fun sortedFor_name_putsUnnamedTapesLastNewestFirst() {
    val tapes = listOf(tape("old", 1), tape("named", 2, name = "Zoo"), tape("new", 3))

    assertEquals(listOf("named", "new", "old"), tapes.sortedFor(ShelfOrder.Name).ids())
  }
}

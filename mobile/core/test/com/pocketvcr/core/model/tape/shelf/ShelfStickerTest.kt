package com.pocketvcr.core.model.tape.shelf

import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

private fun tape(
  id: String,
  added: Long,
  played: Long? = null,
) = tape(
  VideoRef.File(id),
  id = id,
  addedAt = Instant.fromEpochSeconds(added),
  lastPlayedAt = played?.let { Instant.fromEpochSeconds(it) },
)

class ShelfStickerTest {
  @Test
  fun stickerOn_unplayedTapes_isTheNewest() {
    val tapes = listOf(tape("old", 1), tape("newer", 2))

    assertEquals(TapeId("newer"), stickerOn(tapes, emptySet()))
  }

  @Test
  fun stickerOn_missingTape_isNone() {
    assertNull(stickerOn(listOf(tape("a", 1)), setOf(TapeId("a"))))
  }

  @Test
  fun stickerOn_newestUnplayedIsMissing_isTheNextUnplayed() {
    val tapes = listOf(tape("old", 1), tape("newer", 2))

    assertEquals(TapeId("old"), stickerOn(tapes, setOf(TapeId("newer"))))
  }

  @Test
  fun stickerOn_everythingPlayed_isNone() {
    val tapes = listOf(tape("a", 1, played = 5), tape("b", 2, played = 9))

    assertNull(stickerOn(tapes, emptySet()))
  }
}

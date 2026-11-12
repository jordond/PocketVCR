package app.bekindrewind.core.domain.tape

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private fun tape(
  id: String,
  added: Long,
  played: Long? = null,
  rewound: Boolean = true,
) = Tape(
  id = TapeId(id),
  name = null,
  video = VideoRef.File(id),
  duration = 1.minutes,
  addedAt = Instant.fromEpochSeconds(added),
  sleeve = Sleeve.Magenta,
  lastPlayedAt = played?.let { Instant.fromEpochSeconds(it) },
  ejectedRewound = rewound,
)

class ShelfStickerTest {
  @Test
  fun stickerOn_unplayedTape_isNew() {
    val tapes = listOf(tape("old", 1), tape("newer", 2))

    assertEquals(TapeId("newer") to ShelfSticker.New, stickerOn(tapes, emptySet()))
  }

  @Test
  fun stickerOn_lastPlayedNotRewound_isBeKindRewind() {
    val tapes = listOf(tape("a", 1, played = 5), tape("b", 2, played = 9, rewound = false))

    assertEquals(TapeId("b") to ShelfSticker.BeKindRewind, stickerOn(tapes, emptySet()))
  }

  @Test
  fun stickerOn_missingTape_isNone() {
    assertNull(stickerOn(listOf(tape("a", 1)), setOf(TapeId("a"))))
  }

  @Test
  fun stickerOn_newBeatsBeKindRewind() {
    val tapes = listOf(tape("played", 1, played = 9, rewound = false), tape("fresh", 2))

    assertEquals(TapeId("fresh") to ShelfSticker.New, stickerOn(tapes, emptySet()))
  }

  @Test
  fun stickerOn_everythingRewound_isNone() {
    val tapes = listOf(tape("a", 1, played = 5), tape("b", 2, played = 9))

    assertNull(stickerOn(tapes, emptySet()))
  }

  @Test
  fun stickerOn_olderPlayNotRewound_isNone() {
    val tapes = listOf(tape("a", 1, played = 5, rewound = false), tape("b", 2, played = 9))

    assertNull(stickerOn(tapes, emptySet()))
  }
}

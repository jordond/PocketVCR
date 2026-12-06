package com.pocketvcr.core.model.analytics

import com.pocketvcr.core.model.settings.DeckStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class BucketsTest {
  @Test
  fun countBucket_ofEachEdge() {
    assertEquals(
      listOf(
        "0",
        "0",
        "1",
        "2-3",
        "2-3",
        "4-6",
        "4-6",
        "7+",
        "7+",
      ),
      listOf(-1, 0, 1, 2, 3, 4, 6, 7, 500).map {
        CountBucket.of(it).wire
      },
    )
  }

  @Test
  fun durationBucket_ofEachEdge() {
    val durations =
      listOf(0.seconds, 29.seconds, 30.seconds, 2.minutes, 10.minutes, 29.minutes, 30.minutes, 600.minutes)
    assertEquals(
      listOf("<30s", "<30s", "<2m", "<10m", "<30m", "<30m", "30m+", "30m+"),
      durations.map {
        DurationBucket.of(it).wire
      },
    )
  }

  @Test
  fun daysBucket_ofEachEdge() {
    assertEquals(
      listOf("0", "0", "1", "2-6", "2-6", "7-29", "7-29", "30+"),
      listOf(-3, 0, 1, 2, 6, 7, 29, 30).map {
        DaysBucket.of(it).wire
      },
    )
  }

  @Test
  fun token_ofAnEnumName_isLowercaseWithUnderscores() {
    assertEquals("rec_room", token("RecRoom"))
    assertEquals("gold_card", token(DeckStyle.GoldCard.name))
    assertEquals("sp", token("SP"))
    assertEquals("p1080", token("P1080"))
    assertEquals("recently_played", token("RecentlyPlayed"))
    assertEquals("on", token(true))
  }

  @Test
  fun token_ofALongName_isCutToWhatTheServerTakes() {
    assertEquals(24, token("A".repeat(10) + "b".repeat(40)).length)
  }
}

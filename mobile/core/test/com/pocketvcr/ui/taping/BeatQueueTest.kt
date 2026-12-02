package com.pocketvcr.ui.taping

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BeatQueueTest {
  @Test
  fun ready_noVideoReady_queuesNothing() {
    val queue = BeatQueue(videos = 3).ready(count = 0, nowMillis = 1_000)

    assertTrue(queue.beats.isEmpty())
    assertNull(queue.endMillis)
  }

  @Test
  fun ready_threeVideosAtOnce_playOneAfterAnotherEachItsWholeLength() {
    val queue = BeatQueue(videos = 3).ready(count = 3, nowMillis = 1_000)

    assertEquals(
      listOf(Beat(0, 1_000, BeatMillis), Beat(1, 1_450, BeatMillis), Beat(2, 1_900, BeatMillis)),
      queue.beats,
    )
    assertEquals(2_350, queue.endMillis)
  }

  @Test
  fun ready_aVideoReadyWhileABeatPlays_waitsForThatBeatToEnd() {
    val queue = BeatQueue(videos = 3).ready(count = 1, nowMillis = 1_000).ready(count = 2, nowMillis = 1_200)

    assertEquals(Beat(1, 1_450, BeatMillis), queue.beats.last())
  }

  @Test
  fun ready_aVideoReadyAfterTheBeatsHaveEnded_playsAtOnce() {
    val queue = BeatQueue(videos = 3).ready(count = 1, nowMillis = 1_000).ready(count = 2, nowMillis = 5_000)

    assertEquals(Beat(1, 5_000, BeatMillis), queue.beats.last())
  }

  @Test
  fun ready_theSameCountAgainOrALowerOne_changesNothing() {
    val queue = BeatQueue(videos = 3).ready(count = 2, nowMillis = 1_000)

    assertEquals(queue, queue.ready(count = 2, nowMillis = 1_100))
    assertEquals(queue, queue.ready(count = 1, nowMillis = 1_100))
  }

  @Test
  fun ready_moreThanTheAddHas_queuesOnlyItsVideos() {
    assertEquals(3, BeatQueue(videos = 3).ready(count = 9, nowMillis = 0).beats.size)
  }

  @Test
  fun ready_fourVideosOrFewer_neverShortenABeat() {
    val queue = BeatQueue(videos = 4).ready(count = 4, nowMillis = 0)

    assertTrue(queue.beats.all { it.lengthMillis == BeatMillis })
  }

  @Test
  fun ready_aBacklogOnALongTape_clearsWithinTheBacklogTime() {
    val queue = BeatQueue(videos = 12).ready(count = 12, nowMillis = 1_000)

    assertEquals(12, queue.beats.size)
    assertEquals(1_000 + BacklogMillis, queue.endMillis)
    assertTrue(queue.beats.all { it.lengthMillis == BacklogMillis / 12 })
  }

  @Test
  fun ready_aFewWaitingOnALongTape_keepTheirWholeLength() {
    val queue = BeatQueue(videos = 12).ready(count = 2, nowMillis = 0)

    assertTrue(queue.beats.all { it.lengthMillis == BeatMillis })
  }

  @Test
  fun ready_moreVideosWhileABacklogWaits_timesTheWaitingBeatsAgainAndKeepsTheOneBegun() {
    val first = BeatQueue(videos = 12).ready(count = 2, nowMillis = 0)

    val queue = first.ready(count = 12, nowMillis = 100)

    assertEquals(first.beats.first(), queue.beats.first())
    // Eleven wait, and each takes a whole number of milliseconds.
    assertEquals(BeatMillis + 11 * (BacklogMillis / 11), queue.endMillis)
    assertEquals(List(12) { it }, queue.beats.map { it.index })
  }

  @Test
  fun dropWaiting_keepsTheBeatsBegunAndForgetsTheRest() {
    val queue = BeatQueue(videos = 3).ready(count = 3, nowMillis = 1_000)

    assertEquals(listOf(0, 1), queue.dropWaiting(nowMillis = 1_500).beats.map { it.index })
  }

  @Test
  fun at_beforeDuringAndAfterTheBeats_saysWhichPlaysAndHowManyAreDone() {
    val queue = BeatQueue(videos = 2).ready(count = 2, nowMillis = 1_000)

    assertEquals(BeatMoment(done = 0, playing = null, progress = 0f), queue.at(900))
    assertEquals(BeatMoment(done = 0, playing = 0, progress = 0f), queue.at(1_000))
    assertEquals(BeatMoment(done = 1, playing = 1, progress = 0.5f), queue.at(1_675))
    assertEquals(BeatMoment(done = 2, playing = null, progress = 0f), queue.at(1_900))
  }
}

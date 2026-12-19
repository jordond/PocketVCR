package com.pocketvcr.feature.library.ui.contents

import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.library.ui.contents.TapeContentsModel.Event
import com.pocketvcr.testing.playable
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class TapeContentsFindTest : TapeContentsModelTestBase() {
  private val found = VideoRef.File("found.mp4")

  @Test
  fun findVideo_aGoneVideo_opensThePicker() =
    test {
      val made = shelve(2)
      access.gone = setOf(made.parts[1].video)
      val model = open(made)
      val seen = eventsOf(model)

      model.findVideo(made.parts[1].id)
      runCurrent()

      assertEquals(listOf<Any>(Event.FindVideo(made.parts[1].id)), seen)
    }

  @Test
  fun findVideo_aVideoThatPlays_opensNothing() =
    test {
      val made = shelve(2)
      val model = open(made)
      val seen = eventsOf(model)

      model.findVideo(made.parts[1].id)
      runCurrent()

      assertTrue(seen.isEmpty())
    }

  @Test
  fun foundVideo_takesThePlaceOfTheGoneVideo() =
    test {
      val made = shelve(2)
      val part = made.parts[1].id
      access.gone = setOf(made.parts[1].video)
      prober.outcome = playable(1.minutes)
      val model = open(made)
      model.findVideo(part)

      model.foundVideo(part, listOf(found))
      runCurrent()

      assertEquals(
        found,
        repository.current
          .single()
          .parts[1]
          .video,
      )
      assertFalse(part in model.state.value.gone)
    }

  @Test
  fun foundVideo_thatCannotBeRead_saysSo() =
    test {
      val made = shelve(2)
      access.gone = setOf(made.parts[1].video)
      val model = open(made)
      val seen = eventsOf(model)
      model.findVideo(made.parts[1].id)

      model.foundVideo(made.parts[1].id, listOf(found))
      runCurrent()

      assertEquals(listOf<Any>(Event.FindVideo(made.parts[1].id), Event.Unreadable), seen)
      assertEquals(
        made.parts[1].video,
        repository.current
          .single()
          .parts[1]
          .video,
      )
    }

  @Test
  fun foundVideo_aVideoTheTapeHolds_saysItCannotBeUsed() =
    test {
      val made = shelve(2)
      access.gone = setOf(made.parts[1].video)
      prober.outcome = playable(1.minutes)
      val model = open(made)
      val seen = eventsOf(model)
      model.findVideo(made.parts[1].id)

      model.foundVideo(made.parts[1].id, listOf(made.parts[0].video))
      runCurrent()

      assertEquals(listOf<Any>(Event.FindVideo(made.parts[1].id), Event.Unreadable), seen)
    }

  @Test
  fun foundVideo_ofAnotherLengthForATrimmedVideo_saysTheTrimWasCleared() =
    test {
      val made = shelve(2)
      val part = made.parts[1]
      repository.setTrim(made.id, part.id, 5.seconds, 20.seconds)
      access.gone = setOf(part.video)
      prober.outcome = playable(part.sourceLength + 5.seconds)
      val model = open(made)
      val seen = eventsOf(model)

      model.foundVideo(part.id, listOf(found))
      runCurrent()

      assertTrue(Event.TrimCleared in seen)
    }
}

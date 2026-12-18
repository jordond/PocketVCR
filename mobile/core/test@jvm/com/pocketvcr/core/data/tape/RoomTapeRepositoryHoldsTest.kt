package com.pocketvcr.core.data.tape

import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Shared = VideoRef.File("shared.mp4")
private val Length = 2.minutes

class RoomTapeRepositoryHoldsTest {
  private val rig = RoomTapeRig()
  private val repository = rig.repository

  @AfterTest
  fun tearDown() = rig.close()

  @Test
  fun holdsElsewhere_aVideoOnlyOnTheTapeAsked_isFalse() =
    runTest {
      val tape = repository.addVideo(Shared, Length)

      assertFalse(repository.holdsElsewhere(Shared, tape.parts.mapTo(mutableSetOf()) { it.id }))
    }

  @Test
  fun holdsElsewhere_aVideoAnotherTapeHolds_isTrue() =
    runTest {
      val tape = repository.addVideo(Shared, Length)
      repository.addVideo(Shared, Length, reuse = TapeReuse.Never)

      assertTrue(repository.holdsElsewhere(Shared, tape.parts.mapTo(mutableSetOf()) { it.id }))
    }

  @Test
  fun holdsElsewhere_aVideoOnAnUndoOffer_isTrue() =
    runTest {
      val tape = repository.addVideo(Shared, Length)
      val other = repository.addVideo(Shared, Length, reuse = TapeReuse.Never)
      repository.remove(other.id, rig.onOffer::hold)

      assertTrue(repository.holdsElsewhere(Shared, tape.parts.mapTo(mutableSetOf()) { it.id }))
    }
}

package com.pocketvcr.core.domain.tape.play

import com.pocketvcr.core.model.tape.play.PartLoss
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.testing.videoInfo
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

private val A = VideoRef.Asset("a")
private val B = VideoRef.Asset("b")
private val Length = 1.minutes

class DefaultTapeAvailabilityTest {
  private val access = FakeVideoAccess()
  private val copies = FakeTapeCopies()
  private val availability = DefaultTapeAvailability(access, copies)
  private val made = tape(A, B, length = Length)

  @Test
  fun lost_aGoneVideoWhoseCopyIsHeld_isCopyOnlyAndNotGone() =
    runTest {
      access.gone = setOf(B)
      copies.store(B, videoInfo(Length))

      assertEquals(PartLoss(copyOnly = setOf(made.parts[1].id)), availability.lost(made))
    }

  @Test
  fun lost_aGoneVideoWithNoCopy_isGone() =
    runTest {
      access.gone = setOf(B)

      assertEquals(PartLoss(gone = setOf(made.parts[1].id)), availability.lost(made))
    }

  @Test
  fun lost_aGoneVideoWhoseIdNowNamesAnotherVideo_missesTheCopyAndIsGone() =
    runTest {
      access.gone = setOf(B)
      copies.store(B, videoInfo(Length))
      copies.restamped = setOf(B)

      assertEquals(PartLoss(gone = setOf(made.parts[1].id)), availability.lost(made))
    }

  @Test
  fun lost_aGoneVideoWhoseCopyIsHeldUnderALimitedSelection_isCopyOnlyAndMayBeOutside() =
    runTest {
      access.limited = true
      access.gone = setOf(A, B)
      copies.store(A, videoInfo(Length))

      val loss = availability.lost(made)

      assertEquals(setOf(made.parts[0].id), loss.copyOnly)
      assertEquals(setOf(made.parts[1].id), loss.gone)
      assertEquals(setOf(made.parts[0].id, made.parts[1].id), loss.outside)
    }

  @Test
  fun lost_aGoneVideoWhoseCopyIsHeldWithFullAccess_isNotSaidToBeOutside() =
    runTest {
      access.gone = setOf(A)
      copies.store(A, videoInfo(Length))

      assertEquals(emptySet(), availability.lost(made).outside)
    }

  @Test
  fun lost_ofSeveralTapes_hasAnEntryForATapeWithOnlyACopyHeldAndNoneForAWholeOne() =
    runTest {
      val other = tape(VideoRef.Asset("c"), id = "other", length = Length)
      access.gone = setOf(A)
      copies.store(A, videoInfo(Length))

      val losses = availability.lost(listOf(made, other))

      assertEquals(setOf(made.id), losses.keys)
      assertEquals(emptySet(), losses.getValue(made.id).gone)
    }
}

package com.pocketvcr.feature.library.ui.contents

import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.platform.media.BlankImageBitmap
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

internal class TapeContentsDrawingTest : TapeContentsModelTestBase() {
  @Test
  fun pictures_eachVideo_isMadeOnceWhileNothingAboutItChanges() =
    test {
      val made = shelve(2)
      pictures.picture = BlankImageBitmap()
      val model = open(made)

      model.move(made.parts[1].id, 0)
      runCurrent()

      assertEquals(parts(made).toSet(), pictures.made.toSet())
      assertEquals(2, pictures.made.size)
      assertEquals(parts(made).toSet(), model.state.value.pictures.keys)
    }

  @Test
  fun pictures_videoThatWasNotReadyAndHadNone_isMadeAgainOnceItIsReady() =
    test {
      val made = shelve(2)
      val waiting = made.parts[1].id
      repository.setReady(made.id, waiting, false)
      pictures.picture = null
      val model = open(made)
      assertFalse(waiting in model.state.value.pictures)

      pictures.picture = BlankImageBitmap()
      repository.setReady(made.id, waiting, true)
      runCurrent()

      assertTrue(waiting in model.state.value.pictures)
      assertEquals(2, pictures.made.count { it == waiting })
    }

  @Test
  fun pictures_startOfTheTrimMoves_isMadeAgain() =
    test {
      val made = shelve(2)
      val first = made.parts[0].id
      pictures.picture = BlankImageBitmap()
      val model = open(made)
      val before =
        model.state.value.pictures
          .getValue(first)
      val after = BlankImageBitmap()
      pictures.picture = after

      repository.setTrim(made.id, first, 20.seconds, null)
      runCurrent()

      assertEquals(2, pictures.made.count { it == first })
      assertTrue(
        model.state.value.pictures
          .getValue(first) !== before,
      )
    }

  @Test
  fun pictures_startOfTheTrimMovesAndNoneCanBeMade_dropsTheOldFrame() =
    test {
      val made = shelve(2)
      val first = made.parts[0].id
      pictures.picture = BlankImageBitmap()
      val model = open(made)
      pictures.picture = null

      repository.setTrim(made.id, first, 20.seconds, null)
      runCurrent()

      assertFalse(first in model.state.value.pictures)
    }

  @Test
  fun pictures_onlyTheEndOfTheTrimMoves_isMadeAgainSinceTheFrameMovesWithIt() =
    test {
      val made = shelve(2)
      val first = made.parts[0].id
      pictures.picture = BlankImageBitmap()
      open(made)

      repository.setTrim(made.id, first, null, 20.seconds)
      runCurrent()

      assertEquals(2, pictures.made.count { it == first })
    }

  @Test
  fun pictures_trimChangesNothingAboutWhereTheFrameIs_isNotMadeAgain() =
    test {
      val made = shelve(2)
      val first = made.parts[0].id
      pictures.picture = BlankImageBitmap()
      open(made)

      repository.setTrim(made.id, first, null, null)
      runCurrent()

      assertEquals(1, pictures.made.count { it == first })
    }

  @Test
  fun pictures_videoTakenOff_isDropped() =
    test {
      val made = shelve(3)
      pictures.picture = BlankImageBitmap()
      val model = open(made)

      model.takeOff(made.parts[1].id)
      runCurrent()

      assertEquals(setOf(made.parts[0].id, made.parts[2].id), model.state.value.pictures.keys)
    }

  @Test
  fun probe_theTapeChangesAfterItWasProbed_probesNothingAgain() =
    test {
      val made = shelve(3)
      open(made)

      repository.setTrim(made.id, made.parts[0].id, 5.seconds, null)
      runCurrent()

      assertEquals(1, fit.fitted.size)
      assertEquals(
        parts(made),
        fit.fitted
          .single()
          .parts
          .map { it.id },
      )
    }

  @Test
  fun probe_aVideoBecomesReady_isProbedAlone() =
    test {
      val made = shelve(3)
      val waiting = made.parts[2].id
      repository.setReady(made.id, waiting, false)
      open(made)

      repository.setReady(made.id, waiting, true)
      runCurrent()

      assertEquals(
        listOf(parts(made).dropLast(1), listOf(waiting)),
        fit.fitted.map { tape -> tape.parts.map { it.id } },
      )
    }

  @Test
  fun probe_theScreenResumes_probesEveryVideoAgain() =
    test {
      val made = shelve(2)
      val model = open(made)

      model.refresh()
      runCurrent()

      assertEquals(listOf(parts(made), parts(made)), fit.fitted.map { tape -> tape.parts.map { it.id } })
    }

  @Test
  fun probe_aProbeFailsOnResume_keepsTheFitFoundBefore() =
    test {
      val made = shelve(2)
      val first = made.parts[0].id
      fit.outcome = { mapOf(first to 30.seconds) }
      val model = open(made)
      fit.outcome = { emptyMap() }

      model.refresh()
      runCurrent()

      assertEquals(mapOf<PartId, kotlin.time.Duration>(first to 30.seconds), model.state.value.probed)
    }
}

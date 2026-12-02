package com.pocketvcr.feature.library.ui.contents

import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.TapeId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

internal class TapeContentsPictureTest : TapeContentsModelTestBase() {
  private suspend fun turnOf(index: Int): PictureTurn =
    repository
      .tape(TapeId("tape"))
      .first()!!
      .parts[index]
      .turn

  @Test
  fun turn_tappedTwiceAtOnce_storesTwoQuarters() =
    test {
      val made = shelve(3)
      val model = open(made)

      model.turn(made.parts[1].id)
      model.turn(made.parts[1].id)
      runCurrent()

      assertEquals(PictureTurn(quarters = 2), turnOf(1))
      assertEquals(PictureTurn.None, turnOf(0))
    }

  @Test
  fun flip_thenTurn_turnsThePictureAsItIsSeen() =
    test {
      val made = shelve(3)
      val model = open(made)

      model.flip(made.parts[1].id)
      model.turn(made.parts[1].id)
      runCurrent()

      assertEquals(PictureTurn(quarters = 3, mirrored = true), turnOf(1))
    }

  @Test
  fun resetPicture_aTurnedVideo_isAsItsVideoHasIt() =
    test {
      val made = shelve(3)
      val model = open(made)
      model.turn(made.parts[1].id)
      model.flip(made.parts[1].id)
      runCurrent()

      model.resetPicture(made.parts[1].id)
      runCurrent()

      assertEquals(PictureTurn.None, turnOf(1))
    }

  @Test
  fun turn_theVideoLookedAt_loadsItsCopyAgainTurnedAndReadsThePictureAgain() =
    test {
      val made = shelve(3)
      trimmable(made)
      val model = open(made)
      model.look(made.parts[1].id, 4.seconds)
      runCurrent()

      model.turn(made.parts[1].id)
      runCurrent()

      assertEquals(listOf(PictureTurn.None, PictureTurn(quarters = 1)), player.clips.map { it.turn })
      assertEquals(listOf(listOf(4.seconds), listOf(4.seconds)), player.framesAsked)
    }

  @Test
  fun turn_anotherVideoThanTheOneLookedAt_loadsNothing() =
    test {
      val made = shelve(3)
      trimmable(made)
      val model = open(made)
      model.look(made.parts[1].id, 4.seconds)
      runCurrent()

      model.turn(made.parts[2].id)
      runCurrent()

      assertEquals(1, player.clips.size)
    }

  @Test
  fun turn_theFirstVideo_offersTheLabelAgain() =
    test {
      val made = shelve(3)
      val model = open(made)
      runCurrent()
      assertNull(model.state.value.offers.label)

      model.turn(made.parts[0].id)
      runCurrent()

      assertEquals(LabelOffer.OldPicture, model.state.value.offers.label)
    }

  @Test
  fun trim_aTurnedVideo_loadsItsCopyTurned() =
    test {
      val made = shelve(3)
      trimmable(made)
      repository.setTurn(made.id, made.parts[1].id, PictureTurn(quarters = 1, mirrored = true))
      val model = open(made)

      model.trim(made.parts[1].id)
      runCurrent()

      assertEquals(PictureTurn(quarters = 1, mirrored = true), player.clips.last().turn)
    }
}

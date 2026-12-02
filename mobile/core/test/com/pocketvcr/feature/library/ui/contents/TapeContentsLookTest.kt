package com.pocketvcr.feature.library.ui.contents

import com.pocketvcr.ui.trim.TrimTab
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

internal class TapeContentsLookTest : TapeContentsModelTestBase() {
  @Test
  fun look_aVideoWithACopy_loadsItOnceAndReadsThePictureAtEachPlace() =
    test {
      val made = shelve(3)
      trimmable(made)
      val model = open(made)

      model.look(made.parts[1].id, 4.seconds)
      runCurrent()
      model.look(made.parts[1].id, 9.seconds)
      runCurrent()

      assertEquals(1, player.clips.size)
      assertEquals(listOf(listOf(4.seconds), listOf(9.seconds)), player.framesAsked)
      assertEquals(made.parts[1].id, assertNotNull(model.state.value.still).part)
    }

  @Test
  fun look_anotherVideo_loadsItsCopyAndShowsItsPicture() =
    test {
      val made = shelve(3)
      trimmable(made)
      val model = open(made)
      model.look(made.parts[0].id, 4.seconds)
      runCurrent()

      model.look(made.parts[2].id, 1.seconds)
      runCurrent()

      assertEquals(2, player.clips.size)
      assertEquals(made.parts[2].id, assertNotNull(model.state.value.still).part)
    }

  @Test
  fun look_aTrimmedVideo_readsFromWhereItsKeptPartStarts() =
    test {
      val made = shelve(3)
      trimmable(made)
      repository.setTrim(made.id, made.parts[1].id, 10.seconds, 40.seconds)
      val model = open(made)

      model.look(made.parts[1].id, 4.seconds)
      runCurrent()

      assertEquals(listOf(listOf(14.seconds)), player.framesAsked)
    }

  @Test
  fun look_aVideoWithNoCopy_readsNothing() =
    test {
      val made = shelve(3)
      val model = open(made)

      model.look(made.parts[1].id, 4.seconds)
      runCurrent()

      assertEquals(emptyList(), player.clips)
      assertNull(model.state.value.still)
    }

  @Test
  fun look_whileATrimIsOpen_readsNothingAndTheStillIsDropped() =
    test {
      val made = shelve(3)
      trimmable(made)
      val model = open(made)
      model.look(made.parts[0].id, 4.seconds)
      runCurrent()
      model.trim(made.parts[1].id)
      runCurrent()
      val asked = player.framesAsked.size

      model.look(made.parts[0].id, 6.seconds)
      runCurrent()

      assertEquals(asked, player.framesAsked.size)
      assertNull(model.state.value.still)
    }

  @Test
  fun look_afterATrimIsLeft_readsTheTrimmedVideoWithoutLoadingItAgain() =
    test {
      val made = shelve(3)
      trimmable(made)
      val model = open(made)
      model.trim(made.parts[1].id)
      runCurrent()
      model.moveTrim(TrimTab.Start, 10.seconds)
      runCurrent()
      model.leaveTrim()
      val loads = player.clips.size

      model.look(made.parts[1].id, 4.seconds)
      runCurrent()

      assertEquals(loads, player.clips.size)
      assertEquals(made.parts[1].id, assertNotNull(model.state.value.still).part)
    }
}

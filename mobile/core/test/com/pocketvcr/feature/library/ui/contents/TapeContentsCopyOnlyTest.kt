package com.pocketvcr.feature.library.ui.contents

import com.pocketvcr.testing.videoInfo
import com.pocketvcr.ui.contents.RowKind
import com.pocketvcr.ui.contents.RowNote
import com.pocketvcr.ui.contents.noteKinds
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class TapeContentsCopyOnlyTest : TapeContentsModelTestBase() {
  @Test
  fun aGoneVideoWithItsCopyHeld_playsAndSaysItPlaysTheCopy() =
    test {
      val made = shelve(2)
      val gone = made.parts[1]
      access.gone = setOf(gone.video)
      copies.store(gone.video, videoInfo(gone.sourceLength))

      val model = open(made)

      val row = model.state.value.rows[1]
      assertEquals(RowKind.Plays, row.kind)
      assertTrue(row.copyOnly)
      assertEquals(listOf(RowNote.CopyOnly), row.noteKinds(only = false))
      assertEquals(emptySet(), model.state.value.gone)
      assertFalse(fit.fitted.any { tape -> tape.parts.any { it.id == gone.id } })
    }

  @Test
  fun aGoneVideoWithNoCopy_isGoneAndSaysNothingOfACopy() =
    test {
      val made = shelve(2)
      access.gone = setOf(made.parts[1].video)

      val model = open(made)

      val row = model.state.value.rows[1]
      assertEquals(RowKind.Gone, row.kind)
      assertFalse(row.copyOnly)
    }

  @Test
  fun takeOff_aVideoThatPlaysFromItsCopy_saysItsCopyGoesWithIt() =
    test {
      val made = shelve(2)
      val gone = made.parts[1]
      access.gone = setOf(gone.video)
      copies.store(gone.video, videoInfo(gone.sourceLength))
      val model = open(made)

      model.takeOff(gone.id)
      runCurrent()

      assertTrue(
        model.state.value.offers
          .takenOffLastCopy,
      )
    }

  @Test
  fun takeOff_aVideoThatIsHere_saysNothingOfACopy() =
    test {
      val made = shelve(2)
      val model = open(made)

      model.takeOff(made.parts[1].id)
      runCurrent()

      assertEquals(
        1,
        model.state.value.offers.takenOff.size,
      )
      assertFalse(
        model.state.value.offers
          .takenOffLastCopy,
      )
    }
}

package com.pocketvcr.ui.contents

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.designsystem.theme.SleeveColor
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ContentsRowsTest {
  private val made = tape(VideoRef.File("a"), VideoRef.File("b"), VideoRef.File("c"), sleeve = Sleeve.Teal)

  private fun rows(gone: Set<PartId> = emptySet()) =
    contentsRows(made, gone, outside = emptySet(), probed = emptyMap(), preparing = emptyList())

  @Test
  fun contentsRows_everyVideoPlays_videoOneHasTheSleeveColourAndTheRestFollow() {
    assertEquals(listOf(SleeveColor.Teal, SleeveColor.Yellow, SleeveColor.InkSoft), rows().map { it.color })
  }

  @Test
  fun contentsRows_aMissingVideo_hasNoColourAndTheVideosAfterItMoveUpOne() {
    val rows = rows(gone = setOf(made.parts[1].id))

    assertEquals(listOf(1, null, 2), rows.map { it.number })
    assertEquals(listOf(SleeveColor.Teal, null, SleeveColor.Yellow), rows.map { it.color })
  }

  @Test
  fun contentsRows_videoOneMissing_theNextVideoTakesTheSleeveColour() {
    val rows = rows(gone = setOf(made.parts[0].id))

    assertEquals(listOf(null, SleeveColor.Teal, SleeveColor.Yellow), rows.map { it.color })
  }

  @Test
  fun moved_aNewOrder_keepsTheColoursInOrderAndMovesTheVideosBetweenThem() {
    val before = rows(gone = setOf(made.parts[1].id))

    val after = before.moved(from = 2, to = 0)

    assertEquals(listOf(made.parts[2].id, made.parts[0].id, made.parts[1].id), after.map { it.id })
    assertEquals(listOf(SleeveColor.Teal, SleeveColor.Yellow, null), after.map { it.color })
  }

  @Test
  fun contentsRows_aVideoHeldOnlyAsACopy_playsAndSaysSo() {
    val copied = made.parts[1].id

    val rows = contentsRows(made, emptySet(), emptySet(), emptyMap(), emptyList(), copyOnly = setOf(copied))

    assertEquals(listOf(1, 2, 3), rows.map { it.number })
    assertEquals(listOf(false, true, false), rows.map { it.copyOnly })
    assertEquals(listOf(RowNote.CopyOnly), rows[1].noteKinds(only = false))
    assertEquals(emptyList(), rows[0].noteKinds(only = false))
  }
}

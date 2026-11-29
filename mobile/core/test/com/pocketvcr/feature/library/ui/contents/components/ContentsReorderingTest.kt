package com.pocketvcr.feature.library.ui.contents.components

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.ui.contents.ContentsEntry
import com.pocketvcr.ui.contents.RowKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

internal class ContentsReorderingTest {
  private val reordering = ContentsReordering()

  private fun entry(
    id: String,
    kind: RowKind = RowKind.Plays,
  ) = ContentsEntry(
    id = PartId(id),
    kind = kind,
    recordedAt = null,
    number = null,
    length = 1.minutes,
    sourceLength = 1.minutes,
    trimmed = false,
    unfit = false,
    start = Duration.ZERO,
    progress = null,
    outside = false,
  )

  private fun rows(vararg ids: String) = ids.map { entry(it) }

  private fun ContentsReordering.measure(rows: List<ContentsEntry>) = rows.forEach { measured(it.id, RowHeight) }

  private fun ContentsReordering.order() = held?.map { it.id.value }

  @Test
  fun drag_pastHalfTheRowBelow_passesItAndDropsThere() {
    val rows = rows("a", "b", "c")
    reordering.measure(rows)

    reordering.lift(PartId("a"), rows, places = 3)
    reordering.drag(RowHeight / 2f + 1f)

    assertEquals(listOf("b", "a", "c"), reordering.order())
    assertEquals(1, reordering.drop())
  }

  @Test
  fun drag_lessThanHalfARow_staysWhereItWas() {
    val rows = rows("a", "b", "c")
    reordering.measure(rows)

    reordering.lift(PartId("b"), rows, places = 3)
    reordering.drag(RowHeight / 2f - 1f)

    assertEquals(listOf("a", "b", "c"), reordering.order())
    assertNull(reordering.drop())
  }

  @Test
  fun drag_upPastTwoRows_passesBoth() {
    val rows = rows("a", "b", "c")
    reordering.measure(rows)

    reordering.lift(PartId("c"), rows, places = 3)
    reordering.drag(-RowHeight * 2f)

    assertEquals(listOf("c", "a", "b"), reordering.order())
    assertEquals(0, reordering.drop())
  }

  @Test
  fun drag_pastTheLastVideo_stopsBeforeARowThatFailed() {
    val rows = rows("a", "b") + entry("failed", RowKind.Failed)
    reordering.measure(rows)

    reordering.lift(PartId("a"), rows, places = 2)
    reordering.drag(RowHeight * 5f)

    assertEquals(listOf("b", "a", "failed"), reordering.order())
  }

  @Test
  fun drag_afterAVideoWasTakenOffAndThePlacesAreStale_staysInsideTheRows() {
    val rows = rows("a", "b")
    reordering.measure(rows)

    reordering.lift(PartId("b"), rows, places = 3)
    reordering.drag(RowHeight * 5f)

    assertEquals(listOf("a", "b"), reordering.order())
    assertNull(reordering.drop())
  }

  @Test
  fun drag_afterAVideoWasTakenOffAndThePlacesAreRight_passesWhatIsLeft() {
    val rows = rows("b", "c")
    reordering.measure(rows)

    reordering.lift(PartId("b"), rows, places = rows.size)
    reordering.drag(RowHeight * 5f)

    assertEquals(listOf("c", "b"), reordering.order())
  }

  @Test
  fun cancel_aHeldRow_putsTheRowsBackAndLetsGo() {
    val rows = rows("a", "b")
    reordering.measure(rows)
    reordering.lift(PartId("a"), rows, places = 2)
    reordering.drag(RowHeight.toFloat())

    reordering.cancel()

    assertNull(reordering.held)
    assertNull(reordering.lifted)
  }

  private companion object {
    const val RowHeight = 100
  }
}

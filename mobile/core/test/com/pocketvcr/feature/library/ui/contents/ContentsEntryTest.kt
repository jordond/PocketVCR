package com.pocketvcr.feature.library.ui.contents

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.ui.contents.ContentsEntry
import com.pocketvcr.ui.contents.RowKind
import com.pocketvcr.ui.contents.RowNote
import com.pocketvcr.ui.contents.RowTag
import com.pocketvcr.ui.contents.SheetLine
import com.pocketvcr.ui.contents.markKind
import com.pocketvcr.ui.contents.noteKinds
import com.pocketvcr.ui.contents.sheetEntries
import com.pocketvcr.ui.contents.sheetLine
import com.pocketvcr.ui.contents.tagKind
import com.pocketvcr.ui.sleeve.OrderMarkKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

internal class ContentsEntryTest {
  private fun entry(
    id: String,
    kind: RowKind = RowKind.Plays,
    number: Int? = null,
  ) = ContentsEntry(
    id = PartId(id),
    kind = kind,
    recordedAt = null,
    number = number,
    length = 1.minutes,
    sourceLength = 1.minutes,
    trimmed = false,
    unfit = false,
    start = Duration.ZERO,
    progress = null,
    outside = false,
  )

  @Test
  fun markKind_videoThatPlays_isItsNumber() {
    assertEquals(OrderMarkKind.Numbered(3), entry("a", number = 3).markKind())
  }

  @Test
  fun markKind_videoBeingMadeReady_isAnEmptyRing() {
    assertEquals(OrderMarkKind.Empty, entry("a", RowKind.Preparing).markKind())
  }

  @Test
  fun markKind_videoThatWasStopped_isAnEmptyRing() {
    assertEquals(OrderMarkKind.Empty, entry("a", RowKind.Stopped).markKind())
  }

  @Test
  fun canRetry_onlyAVideoOnTheTapeWhoseCopyFailedOrWasStopped_offersToTryAgain() {
    assertEquals(
      listOf(RowKind.Uncopied, RowKind.Stopped),
      RowKind.entries.filter { entry("a", it).canRetry },
    )
  }

  @Test
  fun canMove_onATapeOfSeveral_isForAVideoThatPlaysOrIsBeingMadeReady() {
    assertEquals(
      listOf(RowKind.Plays, RowKind.Preparing),
      RowKind.entries.filter { entry("a", it).canMove(videos = 3) },
    )
    assertEquals(emptyList(), RowKind.entries.filter { entry("a", it).canMove(videos = 1) })
  }

  @Test
  fun sheetLine_aVideoWhoseCopyFailedOrWasStopped_saysSoAndNotThatItIsStillBeingMadeReady() {
    assertEquals(SheetLine.Uncopied, entry("a", RowKind.Uncopied).sheetLine(playing = false))
    assertEquals(SheetLine.Stopped, entry("a", RowKind.Stopped).sheetLine(playing = false))
    assertEquals(SheetLine.NotReady, entry("a", RowKind.Preparing).sheetLine(playing = false))
    assertEquals(SheetLine.Playing, entry("a", number = 1).sheetLine(playing = true))
    assertEquals(SheetLine.Length, entry("a", number = 1).sheetLine(playing = false))
  }

  @Test
  fun markKind_videoGoneOrFailed_isTheGoneMark() {
    assertEquals(OrderMarkKind.Gone, entry("a", RowKind.Gone).markKind())
    assertEquals(OrderMarkKind.Gone, entry("b", RowKind.Failed).markKind())
    assertEquals(OrderMarkKind.Gone, entry("c", RowKind.Uncopied).markKind())
  }

  @Test
  fun sheetEntries_aVideoThatFailedAndWasLeftOff_isNotListed() {
    val rows =
      listOf(
        entry("a", number = 1),
        entry("failed", RowKind.Failed),
        entry("b", RowKind.Gone),
        entry("c", number = 2),
      )

    assertEquals(listOf("a", "b", "c"), sheetEntries(rows).map { it.id.value })
  }

  @Test
  fun sheetEntries_whateverFailedBeforeIt_keepsEachVideosOwnId() {
    val rows = listOf(entry("failed", RowKind.Failed), entry("a", number = 1), entry("b", number = 2))

    assertEquals(listOf(PartId("a"), PartId("b")), sheetEntries(rows).filter { it.plays }.map { it.id })
  }

  @Test
  fun tagKind_everyKindOfRow_hasTheTagItShows() {
    assertEquals(RowTag.Failed, entry("a", RowKind.Failed).tagKind)
    assertEquals(RowTag.Missing, entry("a", RowKind.Gone).tagKind)
    assertEquals(RowTag.Uncopied, entry("a", RowKind.Uncopied).tagKind)
    assertEquals(RowTag.Stopped, entry("a", RowKind.Stopped).tagKind)
    assertNull(entry("a", RowKind.Preparing).copy(trimmed = true).tagKind)
    assertEquals(RowTag.Unfit, entry("a").copy(unfit = true, trimmed = true).tagKind)
    assertEquals(RowTag.Trimmed, entry("a").copy(trimmed = true).tagKind)
    assertNull(entry("a").tagKind)
  }

  @Test
  fun noteKinds_everyStateOfRow_saysWhatItShouldAndOnlyTapesOfOneSayWhyTakeOffIsDead() {
    assertEquals(listOf(RowNote.Failed), entry("a", RowKind.Failed).noteKinds(only = true))
    assertEquals(listOf(RowNote.Uncopied, RowNote.Only), entry("a", RowKind.Uncopied).noteKinds(only = true))
    assertEquals(listOf(RowNote.Stopped), entry("a", RowKind.Stopped).noteKinds(only = false))
    assertEquals(listOf(RowNote.Stopped, RowNote.Only), entry("a", RowKind.Stopped).noteKinds(only = true))
    assertEquals(listOf(RowNote.Gone), entry("a", RowKind.Gone).noteKinds(only = false))
    assertEquals(listOf(RowNote.Outside), entry("a", RowKind.Gone).copy(outside = true).noteKinds(only = false))
    assertEquals(listOf(RowNote.Waiting), entry("a", RowKind.Preparing).noteKinds(only = false))
    assertEquals(listOf(RowNote.Making), entry("a", RowKind.Preparing).copy(progress = 0.3f).noteKinds(only = false))
    assertEquals(listOf(RowNote.Unfit), entry("a").copy(unfit = true).noteKinds(only = false))
    assertEquals(emptyList(), entry("a").noteKinds(only = false))
    assertEquals(listOf(RowNote.Only), entry("a").noteKinds(only = true))
    assertEquals(listOf(RowNote.Gone, RowNote.Only), entry("a", RowKind.Gone).noteKinds(only = true))
    assertEquals(listOf(RowNote.Unfit, RowNote.Only), entry("a").copy(unfit = true).noteKinds(only = true))
  }
}

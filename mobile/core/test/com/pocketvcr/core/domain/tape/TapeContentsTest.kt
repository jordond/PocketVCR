package com.pocketvcr.core.domain.tape

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private fun part(
  id: String,
  source: Duration,
  from: Duration? = null,
  to: Duration? = null,
  ready: Boolean = true,
) = TapePart(PartId(id), VideoRef.File(id), source, from, to, recordedAt = null, ready = ready)

private fun tapeOf(vararg parts: TapePart) = tape(VideoRef.File("x")).copy(parts = parts.toList())

class TapeContentsTest {
  private val a = part("a", 30.seconds)
  private val b = part("b", 60.seconds, from = 10.seconds, to = 40.seconds)
  private val c = part("c", 20.seconds)
  private val d = part("d", 15.seconds, ready = false)

  @Test
  fun contents_numbersSkipGoneAndNotReadyParts() {
    val entries = tapeOf(a, b, c, d).contents(missing = setOf(PartId("b")))

    assertEquals(listOf(1, null, 2, null), entries.map { it.number })
    assertEquals(listOf(false, true, false, false), entries.map { it.gone })
  }

  @Test
  fun contents_startsAreCountedOverThePartsThatPlay() {
    val entries = tapeOf(a, b, c, d).contents(missing = setOf(PartId("a")))

    assertEquals(listOf(null, 0.seconds, 30.seconds, null), entries.map { it.start })
  }

  @Test
  fun contents_lengthsAreTheTrimmedOnes() {
    val entries = tapeOf(a, b, c).contents()

    assertEquals(listOf(30.seconds, 30.seconds, 20.seconds), entries.map { it.length })
    assertEquals(listOf(0.seconds, 30.seconds, 60.seconds), entries.map { it.start })
  }

  @Test
  fun contents_aTrimThatStillFits_isNotUnfit() {
    assertTrue(tapeOf(a, b).contents().none { it.unfit })
  }

  @Test
  fun contents_aProbedShorterSource_fitsTheTrimAndIsUnfit() {
    val entries = tapeOf(a, b, c).contents(probed = mapOf(b.id to 25.seconds))

    assertEquals(listOf(false, true, false), entries.map { it.unfit })
    assertEquals(15.seconds, entries[1].length)
    assertEquals(45.seconds, entries[2].start)
  }

  @Test
  fun contents_aProbedSourceUnderTwoSecondsPastTheIn_isMadeWhole() {
    val entries = tapeOf(b).contents(probed = mapOf(b.id to 11.seconds))

    assertTrue(entries.single().unfit)
    assertFalse(entries.single().part.trimmed)
    assertEquals(11.seconds, entries.single().length)
  }

  @Test
  fun contents_aTrimSavedAfterTheProbe_showsThroughAndFitsAgain() {
    val probed = mapOf(b.id to 25.seconds)
    val saved = b.copy(from = 5.seconds, to = 20.seconds)

    val entry = tapeOf(saved).contents(probed = probed).single()

    assertFalse(entry.unfit)
    assertEquals(5.seconds, entry.part.from)
    assertEquals(15.seconds, entry.length)
  }

  @Test
  fun contents_anUntrimmedPartWhoseSourceShrankOrGrew_isNotUnfit() {
    val shrunk = tapeOf(a).contents(probed = mapOf(a.id to 20.seconds)).single()
    val grown = tapeOf(a).contents(probed = mapOf(a.id to 40.seconds)).single()

    assertFalse(shrunk.unfit)
    assertFalse(grown.unfit)
    assertEquals(20.seconds, shrunk.length)
    assertEquals(40.seconds, grown.length)
  }

  @Test
  fun contents_aPartThatBecameReadyAfterTheProbe_isNumbered() {
    val ready = d.copy(ready = true)

    val entries = tapeOf(a, ready).contents(probed = mapOf(ready.id to 15.seconds))

    assertEquals(listOf(1, 2), entries.map { it.number })
  }

  @Test
  fun contents_aGonePartFirst_startsTheNextAtZero() {
    val entries = tapeOf(a, b, c).contents(missing = setOf(a.id))

    assertEquals(listOf(null, 1, 2), entries.map { it.number })
    assertEquals(listOf(null, 0.seconds, 30.seconds), entries.map { it.start })
  }

  @Test
  fun contents_aGonePartLast_leavesTheOthersNumbered() {
    val entries = tapeOf(a, b, c).contents(missing = setOf(c.id))

    assertEquals(listOf(1, 2, null), entries.map { it.number })
    assertEquals(listOf(0.seconds, 30.seconds, null), entries.map { it.start })
  }

  @Test
  fun contents_adjacentGoneParts_areSkippedTogether() {
    val entries = tapeOf(a, b, c).contents(missing = setOf(a.id, b.id))

    assertEquals(listOf(null, null, 1), entries.map { it.number })
    assertEquals(0.seconds, entries[2].start)
  }

  @Test
  fun contents_allGone_hasNoNumbersOrStarts() {
    val entries = tapeOf(a, b).contents(missing = setOf(a.id, b.id))

    assertTrue(entries.all { it.gone && it.number == null && it.start == null })
  }

  @Test
  fun contents_aPartGoneAndNotReady_isGoneWithNoNumber() {
    val entries = tapeOf(a, d).contents(missing = setOf(d.id))

    assertTrue(entries[1].gone)
    assertNull(entries[1].number)
  }

  @Test
  fun contents_aSourceOffTheFrameGrid_startsTheNextOnTheGrid() {
    val off = part("off", 10.seconds + 20.milliseconds)

    val entries = tapeOf(off, a).contents()

    assertEquals(10.seconds, entries[0].length)
    assertEquals(10.seconds, entries[1].start)
  }

  @Test
  fun unfitParts_namesThePartsWhoseTrimWasFitted() {
    val tape = tapeOf(a, b, c)

    assertEquals(setOf(b.id), tape.unfitParts(mapOf(a.id to 20.seconds, b.id to 25.seconds)))
  }

  @Test
  fun contents_notReadyPart_hasNoStart() {
    assertNull(tapeOf(a, d).contents()[1].start)
  }

  @Test
  fun lossOf_countsTheGoneParts() {
    val tape = tapeOf(a, b, c)

    assertEquals(VideoLoss.None, tape.lossOf(emptySet()))
    assertEquals(VideoLoss.Some(2, 3), tape.lossOf(setOf(a.id, c.id)))
    assertEquals(VideoLoss.All, tape.lossOf(setOf(a.id, b.id, c.id)))
  }
}

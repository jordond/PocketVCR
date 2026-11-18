package com.pocketvcr.ui.components

import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

private fun part(
  id: String,
  ready: Boolean = true,
) = TapePart(PartId(id), VideoRef.File(id), 1.minutes, from = null, to = null, recordedAt = null, ready = ready)

class SleeveBlocksTest {
  @Test
  fun sleeveBlocks_tapeOfOne_isNullSoItIsDrawnWhole() {
    assertNull(sleeveBlocks(listOf(part("a")), gone = emptySet()))
    assertNull(sleeveBlocks(listOf(part("a", ready = false)), gone = setOf(PartId("a"))))
  }

  @Test
  fun sleeveBlocks_severalReady_isOneReadyBlockEach() {
    assertEquals(List(3) { SleeveBlock.Ready }, sleeveBlocks(listOf(part("a"), part("b"), part("c")), emptySet()))
  }

  @Test
  fun sleeveBlocks_videoNotReady_isOpen() {
    assertEquals(
      listOf(SleeveBlock.Ready, SleeveBlock.NotReady),
      sleeveBlocks(listOf(part("a"), part("b", ready = false)), emptySet()),
    )
  }

  @Test
  fun sleeveBlocks_videoMarkedReadyWhoseCopyIsBeingMade_isOpen() {
    assertEquals(
      listOf(SleeveBlock.Ready, SleeveBlock.NotReady, SleeveBlock.Missing),
      sleeveBlocks(
        listOf(part("a"), part("b"), part("c")),
        gone = setOf(PartId("c")),
        unmade = setOf(PartId("b"), PartId("c")),
      ),
    )
  }

  @Test
  fun sleeveBlocks_videoGone_isMissingWhetherOrNotItWasReady() {
    assertEquals(
      listOf(SleeveBlock.Missing, SleeveBlock.Missing, SleeveBlock.Ready),
      sleeveBlocks(listOf(part("a"), part("b", ready = false), part("c")), setOf(PartId("a"), PartId("b"))),
    )
  }
}

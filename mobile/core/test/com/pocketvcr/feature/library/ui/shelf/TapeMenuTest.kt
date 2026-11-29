package com.pocketvcr.feature.library.ui.shelf

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.library.ui.common.summary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class TapeMenuTest {
  private val withoutTrim =
    listOf(
      TapeMenuItem.Play,
      TapeMenuItem.AddVideos,
      TapeMenuItem.OnThisTape,
      TapeMenuItem.Edit,
      TapeMenuItem.Export,
      TapeMenuItem.Remove,
    )

  @Test
  fun menu_tapeOfSeveral_hasNoTrim() {
    val made = tape(VideoRef.File("a.mp4"), VideoRef.File("b.mp4"))

    assertEquals(withoutTrim, made.summary().menu())
  }

  @Test
  fun menu_tapeOfOne_hasTrimAfterPlay() {
    val made = tape(VideoRef.File("a.mp4"))

    assertEquals(withoutTrim.take(1) + TapeMenuItem.Trim + withoutTrim.drop(1), made.summary().menu())
  }

  @Test
  fun menu_tapeOfOneWhoseVideoIsGone_hasNoTrim() {
    val made = tape(VideoRef.File("a.mp4"))

    assertEquals(withoutTrim, made.summary(gone = setOf(made.parts.single().id)).menu())
  }

  @Test
  fun menu_tapeOfOneWhoseVideoIsNotReady_hasNoTrim() {
    val made = tape(VideoRef.File("a.mp4"))
    val waiting = made.copy(parts = made.parts.map { it.copy(ready = false) })

    assertFalse(TapeMenuItem.Trim in waiting.summary().menu())
    assertTrue(TapeMenuItem.Trim in made.summary(gone = setOf(PartId("other"))).menu())
  }
}

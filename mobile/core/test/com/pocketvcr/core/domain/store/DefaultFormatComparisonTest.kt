package com.pocketvcr.core.domain.store

import com.pocketvcr.core.domain.export.FakeExportInputs
import com.pocketvcr.core.domain.tape.play.DefaultTapeAvailability
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.FakeExportPreviewer
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.testing.videoInfo
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Only = VideoRef.File("only.mp4")

class DefaultFormatComparisonTest {
  private val previewer = FakeExportPreviewer(draws = true)
  private val inputs = FakeExportInputs()
  private val access = FakeVideoAccess()
  private val copies = FakeTapeCopies()
  private val comparison = DefaultFormatComparison(previewer, inputs, DefaultTapeAvailability(access, copies))
  private val made = tape(Only, length = 3.minutes)

  @Test
  fun compare_aVideoThatIsGoneWithItsCopyHeld_framesItFromTheCopy() =
    runTest {
      access.gone = setOf(Only)
      copies.store(Only, videoInfo(3.minutes))

      assertNotNull(comparison.compare(made, TapeFormat.entries.last()))

      assertEquals(listOf(made.parts), inputs.found.map { it.parts })
      assertEquals(setOf(ExportFrom.Copies), previewer.requests.mapTo(mutableSetOf()) { it.from })
    }

  @Test
  fun compare_aVideoThatIsHere_framesTheVideo() =
    runTest {
      assertNotNull(comparison.compare(made, TapeFormat.entries.last()))

      assertTrue(inputs.found.isEmpty())
      assertEquals(setOf(ExportFrom.Originals), previewer.requests.mapTo(mutableSetOf()) { it.from })
    }
}

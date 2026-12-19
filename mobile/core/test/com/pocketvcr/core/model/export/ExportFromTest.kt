package com.pocketvcr.core.model.export

import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

private val A = VideoRef.File("a.mp4")
private val B = VideoRef.File("b.mp4")

class ExportFromTest {
  @Test
  fun exportFrom_aTapeOfOneWholeVideo_isTheOriginal() {
    assertEquals(ExportFrom.Originals, tape(A).exportFrom())
  }

  @Test
  fun exportFrom_aTapeOfSeveralOrATrimmedOne_isTheCopies() {
    val one = tape(A)

    assertEquals(ExportFrom.Copies, tape(A, B).exportFrom())
    assertEquals(ExportFrom.Copies, one.copy(parts = one.parts.map { it.copy(from = 5.seconds) }).exportFrom())
  }

  @Test
  fun exportFrom_aTapeOfOneWholeVideoThatIsHeldOnlyAsACopy_isTheCopies() {
    val one = tape(A)

    assertEquals(ExportFrom.Copies, one.exportFrom(copyOnly = setOf(one.parts.single().id)))
  }
}

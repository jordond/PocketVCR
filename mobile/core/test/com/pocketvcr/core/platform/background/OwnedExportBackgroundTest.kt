package com.pocketvcr.core.platform.background

import com.pocketvcr.core.domain.background.BackgroundJob
import com.pocketvcr.core.domain.background.CoverStep
import com.pocketvcr.core.domain.background.StoppedBy
import kotlin.test.Test
import kotlin.test.assertEquals

private class RecordingRaw : RawExportBackground {
  val events = mutableListOf<String>()

  override fun begin(
    name: String,
    job: BackgroundJob,
    cancel: (StoppedBy) -> Unit,
  ) {
    events += "begin ${job.name} $name"
  }

  override fun retarget(
    name: String,
    job: BackgroundJob,
    cancel: (StoppedBy) -> Unit,
    fraction: Float,
    step: CoverStep?,
  ) {
    events += "retarget ${job.name} $name $fraction ${step?.index}"
  }

  override fun progress(fraction: Float) {
    events += "progress $fraction"
  }

  override fun end() {
    events += "end"
  }
}

class OwnedExportBackgroundTest {
  private val raw = RecordingRaw()
  private val background = OwnedExportBackground(raw)

  @Test
  fun anExportThatBeginsAndEndsDuringAPrepare_doesNotEndThePreparesCover() {
    val prepare = background.begin("", cancel = {}, BackgroundJob.Prepare)
    prepare.progress(0.3f)

    val export = background.begin("holiday", cancel = {})
    export.progress(0.9f)
    export.end()

    assertEquals(
      listOf(
        "begin Prepare ",
        "progress 0.3",
        "begin Export holiday",
        "progress 0.9",
        "retarget Prepare  0.3 null",
      ),
      raw.events,
    )
    prepare.end()
    assertEquals("end", raw.events.last())
  }

  @Test
  fun restoringACover_retargetsTheOneThatIsAttachedAndNeverBeginsAgain() {
    val prepare = background.begin("", cancel = {}, BackgroundJob.Prepare)
    prepare.step(CoverStep(2, 5))
    val export = background.begin("holiday", cancel = {})

    export.end()

    assertEquals(1, raw.events.count { it.startsWith("begin Prepare") })
    assertEquals("retarget Prepare  0.0 2", raw.events.last())
  }

  @Test
  fun aCoverThatIsNotOnTop_doesNotMoveTheShownProgress() {
    val prepare = background.begin("", cancel = {}, BackgroundJob.Prepare)
    background.begin("holiday", cancel = {})
    raw.events.clear()

    prepare.progress(0.5f)

    assertEquals(emptyList(), raw.events)
  }

  @Test
  fun endingTwice_endsOnce() {
    val export = background.begin("holiday", cancel = {})

    export.end()
    export.end()

    assertEquals(listOf("begin Export holiday", "end"), raw.events)
  }

  @Test
  fun anExportThatFindsAPrepareRunning_endingFirst_leavesThePrepareCovered() {
    val prepare = background.begin("", cancel = {}, BackgroundJob.Prepare)
    val export = background.begin("holiday", cancel = {})

    prepare.end()
    export.end()

    assertEquals("end", raw.events.last())
    assertEquals(1, raw.events.count { it == "end" })
  }
}

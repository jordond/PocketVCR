package com.pocketvcr.core.platform.background

import com.pocketvcr.core.domain.background.BackgroundCover
import com.pocketvcr.core.domain.background.BackgroundJob
import com.pocketvcr.core.domain.background.CoverStep
import com.pocketvcr.core.domain.background.StoppedBy

class FakeExportBackground : ExportBackground {
  val events = mutableListOf<String>()
  var cancel: ((StoppedBy) -> Unit)? = null
  var job: BackgroundJob? = null

  override fun begin(
    name: String,
    cancel: (StoppedBy) -> Unit,
    job: BackgroundJob,
  ): BackgroundCover {
    this.cancel = cancel
    this.job = job
    events += "begin $name"
    return object : BackgroundCover {
      override fun progress(fraction: Float) {
        events += "progress $fraction"
      }

      override fun step(step: CoverStep) {
        events += "step ${step.index} of ${step.of}"
      }

      override fun end() {
        events += "end"
      }
    }
  }
}

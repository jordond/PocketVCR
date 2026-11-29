package com.pocketvcr.core.platform.background

import com.pocketvcr.core.model.background.BackgroundJob
import com.pocketvcr.core.model.background.CoverStep
import com.pocketvcr.core.model.background.StoppedBy

internal class FakeBackgroundCovers : BackgroundCovers {
  sealed interface Event {
    data class Begin(
      val name: String,
    ) : Event

    data class Progress(
      val fraction: Float,
    ) : Event

    data class Step(
      val index: Int,
      val of: Int,
    ) : Event

    data object End : Event
  }

  val events = mutableListOf<Event>()
  var cancel: ((StoppedBy) -> Unit)? = null
  var job: BackgroundJob? = null

  override fun begin(
    name: String,
    cancel: (StoppedBy) -> Unit,
    job: BackgroundJob,
  ): BackgroundCover {
    this.cancel = cancel
    this.job = job
    events += Event.Begin(name)
    return object : BackgroundCover {
      override fun progress(fraction: Float) {
        events += Event.Progress(fraction)
      }

      override fun step(step: CoverStep) {
        events += Event.Step(step.index, step.of)
      }

      override fun end() {
        events += Event.End
      }
    }
  }
}

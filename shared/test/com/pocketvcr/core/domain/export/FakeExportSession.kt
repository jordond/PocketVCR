package com.pocketvcr.core.domain.export

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Holds whatever state a test puts in [current], and records what it was asked to do. */
class FakeExportSession : ExportSession {
  val current = MutableStateFlow<ExportState>(ExportState.Idle)
  override val state: StateFlow<ExportState> = current

  val started = mutableListOf<ExportRequest>()
  override var request: ExportRequest? = null
  var cancels = 0
  var discards = 0

  override fun start(request: ExportRequest) {
    started += request
    this.request = request
    current.value = ExportState.Running(request.tape, fraction = 0f, remaining = null)
  }

  override fun cancel() {
    cancels++
    current.value = ExportState.Idle
  }

  override fun discard() {
    discards++
    current.value = ExportState.Idle
  }
}

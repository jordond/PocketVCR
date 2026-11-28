package com.pocketvcr.core.domain.review

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Counts what it was told. */
class FakeReviewPrompter : ReviewPrompter {
  var saves = 0
  var closes = 0
  var holdOffs = 0

  override val requests: Flow<Unit> = emptyFlow()

  override fun onCopySaved() {
    saves++
  }

  override fun onExportClosed() {
    closes++
  }

  override fun holdOffThisSession() {
    holdOffs++
  }

  override fun setAutomation(on: Boolean) = Unit
}

package com.pocketvcr.core.domain.review

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

internal class FakeReviewPrompter : ReviewPrompter {
  /**
   * Each save's `onScreen`, in order.
   */
  val saves = mutableListOf<Boolean>()
  var closes = 0
  var purchases = 0

  override val requests: Flow<Unit> = emptyFlow()

  override fun onCopySaved(onScreen: Boolean) {
    saves += onScreen
  }

  override fun onExportClosed() {
    closes++
  }

  override fun onPurchased() {
    purchases++
  }

  override fun onAsked() = Unit

  override fun setAutomation(on: Boolean) = Unit
}

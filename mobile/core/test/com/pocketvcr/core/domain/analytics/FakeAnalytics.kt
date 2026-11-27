package com.pocketvcr.core.domain.analytics

import kotlinx.coroutines.flow.MutableStateFlow

/** Keeps what was tracked, in order. */
class FakeAnalytics : Analytics {
  val events = mutableListOf<AnalyticsEvent>()

  override fun track(event: AnalyticsEvent) {
    events += event
  }

  inline fun <reified T : AnalyticsEvent> all(): List<T> = events.filterIsInstance<T>()
}

class FakeUsageCounts(
  override val available: Boolean = true,
  on: Boolean = true,
  noticeShown: Boolean = false,
) : UsageCounts {
  override val on = MutableStateFlow(on)
  override val inDebugBuilds = MutableStateFlow(false)
  override val noticeShown = MutableStateFlow(noticeShown)
  override val status = MutableStateFlow(AnalyticsStatus())
  var sendNows = 0

  override suspend fun setOn(on: Boolean) {
    this.on.value = on
  }

  override suspend fun setInDebugBuilds(on: Boolean) {
    inDebugBuilds.value = on
  }

  override suspend fun markNoticeShown() {
    noticeShown.value = true
  }

  override fun sendNow() {
    sendNows += 1
  }
}

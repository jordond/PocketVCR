package com.pocketvcr.core.data.analytics

import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.AnalyticsStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

internal interface AnalyticsRun :
  Analytics,
  UsageCounts {
  fun setAutomation(on: Boolean)

  /**
   * Starts the pipeline. Events tracked before it wait for it. Only the first call in a run of the app
   * has an effect.
   */
  fun start()
}

internal object NoAnalyticsRun : AnalyticsRun {
  override val available: Boolean get() = false
  override val on: StateFlow<Boolean> = MutableStateFlow(false)
  override val inDebugBuilds: StateFlow<Boolean> = MutableStateFlow(false)
  override val noticeShown: StateFlow<Boolean> = MutableStateFlow(true)
  override val status: StateFlow<AnalyticsStatus> = MutableStateFlow(AnalyticsStatus())

  override fun track(event: AnalyticsEvent) = Unit

  override suspend fun setOn(on: Boolean) = Unit

  override suspend fun setInDebugBuilds(on: Boolean) = Unit

  override suspend fun markNoticeShown() = Unit

  override fun sendNow() = Unit

  override fun setAutomation(on: Boolean) = Unit

  override fun start() = Unit
}

package com.pocketvcr.core.data.analytics

import com.pocketvcr.core.model.analytics.AnalyticsEvent

internal object NoAnalytics : Analytics {
  override fun track(event: AnalyticsEvent) = Unit
}

package com.pocketvcr.core.data.analytics

internal class FakeAnalyticsRun : AnalyticsRun by NoAnalyticsRun {
  var starts = 0
  var automation: Boolean? = null

  override fun setAutomation(on: Boolean) {
    automation = on
  }

  override fun start() {
    starts++
  }
}

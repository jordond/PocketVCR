package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.model.analytics.AnalyticsEvent

/**
 * Counts which of the picture's controls moved while the remote or the picture controls were out, never to what.
 */
internal class LookTally {
  var tracking = false
  var wear = false
  var speed = false
  var shape = false
  var glass = false
  var hiss = false
  var format = false
  var reset = false

  fun finish(): AnalyticsEvent.LookSaved? {
    if (!(tracking || wear || speed || shape || glass || hiss || format || reset)) return null
    val event = AnalyticsEvent.LookSaved(tracking, wear, speed, shape, glass, hiss, format, reset)
    tracking = false
    wear = false
    speed = false
    shape = false
    glass = false
    hiss = false
    format = false
    reset = false
    return event
  }
}

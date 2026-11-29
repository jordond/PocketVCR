package com.pocketvcr.core.data.analytics

import com.pocketvcr.core.model.analytics.AnalyticsEvent

/**
 * Counts what is used: a closed list of events, each an enum, a flag or a bucket. Never a tape's
 * name, a label's text, a file's name or path, or an exact duration.
 *
 * It is lossy on purpose. [track] costs the caller one small object and nothing else: it never
 * suspends, blocks or throws, and an event is dropped before it costs a frame, a launch or a copy.
 */
internal interface Analytics {
  fun track(event: AnalyticsEvent)
}

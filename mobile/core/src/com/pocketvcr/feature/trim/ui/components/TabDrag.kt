package com.pocketvcr.feature.trim.ui.components

import com.pocketvcr.feature.trim.ui.TabLimit
import com.pocketvcr.feature.trim.ui.TrimDraft
import com.pocketvcr.feature.trim.ui.TrimTab
import kotlin.time.Duration

/**
 * Starts from the tab's own time, with the bar's scale and the draft of the moment the finger went down, so a window
 * that moves later cannot move it. What it adds up stays inside the tab's reach and the stretch the bar shows, so the
 * tab stays under the finger and a reversal at a stop moves it at once. A tab whose reach and the bar's stretch do not
 * meet is held where it is, as is one on a bar with no width. The tab never passes a stop, so the model cannot tell a
 * push against one from a rest on it: the push is reported from here.
 */
internal class TabDrag(
  draft: TrimDraft,
  private val tab: TrimTab,
  private val shown: TrimScale,
  private val trackPx: Float,
) {
  private val own: Duration = draft.at(tab)

  private val reach: ClosedRange<Duration> = draft.reach(tab)

  private val bounds: ClosedRange<Duration> =
    run {
      val low = maxOf(reach.start, shown.start)
      val high = minOf(reach.endInclusive, shown.start + shown.span)
      if (low <= high) low..high else own..own
    }

  var at: Duration = own.coerceIn(bounds)
    private set

  fun move(amountPx: Float): DraggedTab {
    val share = if (trackPx > 0f) amountPx.toDouble() / trackPx else 0.0
    val pushed = if (share.isFinite()) at + shown.span * share else at
    at = pushed.coerceIn(bounds)
    return DraggedTab(at, stopAgainst(pushed))
  }

  // An edge of the bar's stretch is no stop.
  private fun stopAgainst(pushed: Duration): TabLimit? =
    when {
      pushed > at && at == reach.endInclusive -> if (tab == TrimTab.Start) TabLimit.Minimum else TabLimit.VideoEnd
      pushed < at && at == reach.start && tab == TrimTab.End -> TabLimit.Minimum
      else -> null
    }
}

internal data class DraggedTab(
  val at: Duration,
  val stop: TabLimit? = null,
)

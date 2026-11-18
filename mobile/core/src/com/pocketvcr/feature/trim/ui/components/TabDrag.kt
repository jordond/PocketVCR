package com.pocketvcr.feature.trim.ui.components

import com.pocketvcr.feature.trim.ui.Stop
import com.pocketvcr.feature.trim.ui.Tab
import com.pocketvcr.feature.trim.ui.TrimDraft
import kotlin.time.Duration

/**
 * A tab being dragged, in time. It starts at the tab's own time and the bar's scale and the draft
 * are those of the moment the finger went down, so a window that moves later cannot move it. What it
 * adds up stays inside the tab's reach in the draft and inside the stretch the bar shows, where the
 * model would stop the tab, so the tab is under the finger and a reversal at a stop moves it at once.
 * A tab whose reach and the bar's stretch do not meet is held where it is, and so is one on a bar
 * that has no width to be dragged along.
 *
 * Because the tab never passes a stop, the model cannot tell a tab pushed against one from a tab
 * that came to rest on it, so the push is reported from here.
 */
internal class TabDrag(
  draft: TrimDraft,
  private val tab: Tab,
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

  /** The finger moved by [amountPx] along the bar. Gives where the tab is now, and the stop it is pushed against. */
  fun move(amountPx: Float): TabMove {
    val share = if (trackPx > 0f) amountPx.toDouble() / trackPx else 0.0
    val pushed = if (share.isFinite()) at + shown.span * share else at
    at = pushed.coerceIn(bounds)
    return TabMove(at, stopAgainst(pushed))
  }

  /** The end of the tab's reach that [pushed] is beyond while the tab is on it. An edge of the bar's stretch is no stop. */
  private fun stopAgainst(pushed: Duration): Stop? =
    when {
      pushed > at && at == reach.endInclusive -> if (tab == Tab.Start) Stop.Minimum else Stop.VideoEnd
      pushed < at && at == reach.start && tab == Tab.End -> Stop.Minimum
      else -> null
    }
}

/** Where a dragged tab is, and the stop the finger is pushing it against, if it is. */
internal data class TabMove(
  val at: Duration,
  val stop: Stop? = null,
)

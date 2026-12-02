package com.pocketvcr.feature.trim.ui

import com.pocketvcr.ui.trim.TabLimit
import com.pocketvcr.ui.trim.TrimDraft
import com.pocketvcr.ui.trim.TrimTab
import kotlin.time.Duration

internal class TabMove(
  val draft: TrimDraft,
  val notice: TrimNotice?,
)

/**
 * [pushedAgainst] is the stop a drag says it is held at: a dragged tab is never sent past a stop, so the draft alone
 * finds none.
 */
internal fun TrimDraft.tabMoved(
  tab: TrimTab,
  at: Duration,
  pushedAgainst: TabLimit? = null,
): TabMove {
  val moved = moved(tab, at)
  val notice =
    when (moved.stop ?: pushedAgainst) {
      TabLimit.Minimum -> TrimNotice.Minimum
      TabLimit.VideoEnd -> TrimNotice.VideoEnd
      null -> null
    }
  return TabMove(moved.draft, notice)
}

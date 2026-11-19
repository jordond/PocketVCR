package com.pocketvcr.feature.trim.ui

import kotlin.time.Duration

/** A tab of the draft moved to the frame at a time, and the [notice] of why it stopped short when it did. */
internal class TabMove(
  val draft: TrimDraft,
  val notice: Notice?,
)

/**
 * [tab] moved to [at]. [pushedAgainst] is the stop a drag says it is held at: a dragged tab is
 * never sent past a stop, so the draft alone finds none.
 */
internal fun TrimDraft.tabMoved(
  tab: Tab,
  at: Duration,
  pushedAgainst: Stop? = null,
): TabMove {
  val moved = moved(tab, at)
  val notice =
    when (moved.stop ?: pushedAgainst) {
      Stop.Minimum -> Notice.Minimum
      Stop.VideoEnd -> Notice.VideoEnd
      null -> null
    }
  return TabMove(moved.draft, notice)
}

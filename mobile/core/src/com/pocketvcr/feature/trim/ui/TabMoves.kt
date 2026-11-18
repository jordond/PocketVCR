package com.pocketvcr.feature.trim.ui

import kotlin.time.Duration

/** Moves a tab of the draft to the frame at a time, and says why it stopped short when it did. */
internal class TabMoves(
  private val update: ((TrimModel.State) -> TrimModel.State) -> Unit,
  private val state: () -> TrimModel.State,
) {
  /**
   * The time the tab ended up at. [pushedAgainst] is the stop a drag says it is held at: a dragged tab
   * is never sent past a stop, so the draft alone finds none.
   */
  fun set(
    tab: Tab,
    at: Duration,
    pushedAgainst: Stop? = null,
  ): Duration {
    val moved = state().draft.moved(tab, at)
    val notice =
      when (moved.stop ?: pushedAgainst) {
        Stop.Minimum -> Notice.Minimum
        Stop.VideoEnd -> Notice.VideoEnd
        null -> null
      }
    update { it.copy(draft = moved.draft, notice = notice) }
    return moved.draft.at(tab)
  }
}

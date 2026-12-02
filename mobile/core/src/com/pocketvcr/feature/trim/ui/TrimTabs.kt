package com.pocketvcr.feature.trim.ui

import com.pocketvcr.ui.trim.TabLimit
import com.pocketvcr.ui.trim.TrimDraft
import com.pocketvcr.ui.trim.TrimTab
import kotlin.time.Duration

/**
 * A rehearsal is left through [transport] first wherever its picture would be moved.
 */
internal class TrimTabs(
  private val playhead: Playhead,
  private val window: CloseUpWindow,
  private val transport: TrimTransport,
  private val state: () -> TrimModel.State,
  private val updateState: ((TrimModel.State) -> TrimModel.State) -> Unit,
) {
  private var holdingTab = false

  fun wholeVideo() {
    if (!state().canClear) return
    if (state().previewing) transport.leavePreview(playhead.placeNow())
    updateState { it.copy(draft = TrimDraft.whole(it.length), notice = null) }
  }

  /**
   * A rehearsal is ended first, since its picture is the trimmed clip's.
   */
  fun stamp(tab: TrimTab) {
    if (!state().ready) return
    val at = playhead.placeNow()
    if (state().previewing) transport.leavePreview(at)
    setTab(tab, at)
  }

  private fun setTab(
    tab: TrimTab,
    at: Duration,
    pushedAgainst: TabLimit? = null,
  ): Duration {
    val move = state().draft.tabMoved(tab, at, pushedAgainst)
    updateState { it.copy(draft = move.draft, notice = move.notice) }
    return move.draft.at(tab)
  }

  /**
   * The window stays put while the tab is held, so a tab dragged to its edge stops there, and it follows on release.
   */
  fun moveTab(
    tab: TrimTab,
    at: Duration,
    stop: TabLimit? = null,
  ) {
    val current = state()
    if (!current.ready) return
    holdingTab = true
    val held = at == current.draft.at(tab)
    placeTab(tab, if (current.zoomed && !held) at.coerceIn(current.windowStart, current.windowEnd) else at, stop)
  }

  private fun placeTab(
    tab: TrimTab,
    at: Duration,
    pushedAgainst: TabLimit? = null,
  ) {
    val stopped = setTab(tab, at, pushedAgainst)
    val notice = state().notice
    moveTo(stopped)
    if (notice != null) updateState { it.copy(notice = notice) }
  }

  fun nudge(
    tab: TrimTab,
    way: TrimWay,
  ) {
    if (state().ready) placeTab(tab, state().draft.at(tab) + TrimMeasures.Nudge * way.sign)
  }

  /**
   * Also leaves a rehearsal, since a rehearsal's picture is the trimmed clip's.
   */
  fun moveTo(at: Duration) {
    val current = state()
    if (!current.ready) return
    val place = at.coerceIn(Duration.ZERO, current.lastFrame)
    updateState { it.copy(place = place, notice = if (at >= it.length) TrimNotice.VideoEnd else null) }
    follow(place)
    if (current.previewing) transport.leavePreview(place) else playhead.seek(place)
  }

  fun endScrub() {
    playhead.endScrub()
    if (!holdingTab) return
    holdingTab = false
    follow(state().place)
  }

  fun follow(place: Duration) {
    if (holdingTab) return
    window.follow(state(), place)?.let { start -> updateState { it.copy(windowStart = start) } }
  }
}

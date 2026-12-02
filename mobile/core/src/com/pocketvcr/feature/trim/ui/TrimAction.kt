package com.pocketvcr.feature.trim.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.ui.trim.TabLimit
import com.pocketvcr.ui.trim.TrimTab
import kotlin.time.Duration

internal enum class TrimWay(
  val sign: Int,
) {
  Back(-1),
  On(1),
}

@Immutable
internal sealed interface TrimAction {
  data object Back : TrimAction

  data object Keep : TrimAction

  /**
   * Leaves with nothing written.
   */
  data object Discard : TrimAction

  data object CarryOn : TrimAction

  data object WholeVideo : TrimAction

  data object StampStart : TrimAction

  data object StampEnd : TrimAction

  data object Preview : TrimAction

  data object PlayPause : TrimAction

  /**
   * Steps one frame while paused, and jumps while playing.
   */
  data class Outer(
    val way: TrimWay,
  ) : TrimAction

  data class Search(
    val way: TrimWay,
    val held: Boolean,
  ) : TrimAction

  data object ToggleZoom : TrimAction

  data class SeekTo(
    val at: Duration,
  ) : TrimAction

  data object BeginScrub : TrimAction

  data class ScrubTo(
    val at: Duration,
  ) : TrimAction

  data class MoveTab(
    val tab: TrimTab,
    val at: Duration,
    val stop: TabLimit?,
  ) : TrimAction

  data class NudgeTab(
    val tab: TrimTab,
    val way: TrimWay,
  ) : TrimAction

  data object EndScrub : TrimAction
}

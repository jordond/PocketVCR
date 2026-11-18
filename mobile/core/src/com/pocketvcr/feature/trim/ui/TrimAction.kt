package com.pocketvcr.feature.trim.ui

import androidx.compose.runtime.Immutable
import kotlin.time.Duration

/** Which way a key or a nudge moves. */
internal enum class Way(
  val sign: Int,
) {
  Back(-1),
  On(1),
}

@Immutable
internal sealed interface TrimAction {
  /** The back button, and the system's. */
  data object Back : TrimAction

  /** "Keep this part", on the screen and in the question on back. */
  data object Keep : TrimAction

  /** "Don't keep it": leaves with nothing written. */
  data object Discard : TrimAction

  /** "Carry on trimming": closes the question. */
  data object CarryOn : TrimAction

  /** "Whole video": the draft goes back to the whole of the video. */
  data object WholeVideo : TrimAction

  /** `IN`: the start is the place the picture is at. */
  data object StampStart : TrimAction

  /** `OUT`: the end is the place the picture is at. */
  data object StampEnd : TrimAction

  data object Preview : TrimAction

  data object PlayPause : TrimAction

  /** A tap on an outer transport key: one frame while paused, a jump while playing. */
  data class Outer(
    val way: Way,
  ) : TrimAction

  /** An outer transport key held, which is picture search while the picture plays. */
  data class Search(
    val way: Way,
    val held: Boolean,
  ) : TrimAction

  data object ToggleZoom : TrimAction

  /** A tap on the bar. */
  data class SeekTo(
    val at: Duration,
  ) : TrimAction

  /** A finger went down on the bar or a tab, to drag. */
  data object BeginScrub : TrimAction

  /** The finger on the bar is at [at]. */
  data class ScrubTo(
    val at: Duration,
  ) : TrimAction

  /** A tab dragged to [at], and the [stop] the finger is pushing it against, where it is. */
  data class MoveTab(
    val tab: Tab,
    val at: Duration,
    val stop: Stop?,
  ) : TrimAction

  /** A screen reader moved a tab by one step. */
  data class NudgeTab(
    val tab: Tab,
    val way: Way,
  ) : TrimAction

  data object EndScrub : TrimAction
}

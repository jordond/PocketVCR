package com.pocketvcr.feature.trim.ui

import com.pocketvcr.navigation.TrimOrigin
import kotlin.time.Duration

/**
 * Opened from the player: where the picture is on the tape, while it is in the part that was on it.
 */
internal val TrimModel.State.tapeTime: Duration?
  get() =
    if (fromPlayer && opensAtPlace && place >= stored.from && place < stored.to) {
      tapeMark + (place - stored.from)
    } else {
      null
    }

internal val TrimModel.State.status: TrimStatus
  get() =
    when {
      previewing -> TrimStatus.Previewing
      notice == TrimNotice.Minimum -> TrimStatus.Minimum
      notice == TrimNotice.VideoEnd -> TrimStatus.VideoEnd
      notice == TrimNotice.Paused -> TrimStatus.Paused
      notice == TrimNotice.FromPlayer -> TrimStatus.FromPlayer
      unfit && !changed -> TrimStatus.Unfit
      zoomed -> TrimStatus.CloseUp
      draft.whole -> TrimStatus.Whole
      draft.to == draft.length -> TrimStatus.StartSet
      else -> TrimStatus.Both
    }

internal val TrimModel.State.joined: Boolean
  get() = number > 1

internal val TrimModel.State.fromPlayer: Boolean
  get() = origin == TrimOrigin.Player

internal val TrimModel.State.canKeep: Boolean
  get() = ready && !keeping && (changed || unfit)

internal val TrimModel.State.canClear: Boolean
  get() = ready && !draft.whole

internal val TrimModel.State.canZoom: Boolean
  get() = ready && (zoomed || length > TrimMeasures.CloseUp)

internal enum class TrimStatus {
  Whole,
  StartSet,
  Both,
  CloseUp,
  Paused,
  Previewing,
  Minimum,
  VideoEnd,
  FromPlayer,
  Unfit,
}

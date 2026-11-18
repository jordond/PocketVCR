package com.pocketvcr.feature.trim.ui

import com.pocketvcr.ui.navigation.TrimOrigin
import kotlin.time.Duration

/** Opened from the player: where the picture is on the tape, while it is in the part that was on it. */
internal val TrimModel.State.tapeTime: Duration?
  get() =
    if (fromPlayer && opensAtPlace && place >= stored.from && place < stored.to) {
      tapeMark + (place - stored.from)
    } else {
      null
    }

internal val TrimModel.State.status: Status
  get() =
    when {
      previewing -> Status.Previewing
      notice == Notice.Minimum -> Status.Minimum
      notice == Notice.VideoEnd -> Status.VideoEnd
      notice == Notice.Paused -> Status.Paused
      notice == Notice.FromPlayer -> Status.FromPlayer
      unfit && !changed -> Status.Unfit
      zoomed -> Status.CloseUp
      draft.whole -> Status.Whole
      draft.to == draft.length -> Status.StartSet
      else -> Status.Both
    }

/** A video that is not first has the join, which the screen says in a line. */
internal val TrimModel.State.joined: Boolean
  get() = number > 1

internal val TrimModel.State.fromPlayer: Boolean
  get() = origin == TrimOrigin.Player

/** Something is to be written: a change, or a stored trim that has to be written again to fit. */
internal val TrimModel.State.canKeep: Boolean
  get() = ready && !keeping && (changed || unfit)

internal val TrimModel.State.canClear: Boolean
  get() = ready && !draft.whole

/** A video of 30 seconds or less has no close-up. */
internal val TrimModel.State.canZoom: Boolean
  get() = ready && (zoomed || length > Trim.CloseUp)

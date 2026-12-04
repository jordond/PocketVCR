package com.pocketvcr.feature.export.ui

import com.pocketvcr.core.model.export.TapeLeader
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.runtime
import com.pocketvcr.feature.export.ui.ExportModel.State
import kotlin.time.Duration

/**
 * Says whether the copy's format has a leader, and so whether the switch is shown.
 */
internal val State.leaderOffered: Boolean
  get() = copyLook?.let(TapeLeader::applies) == true

/**
 * Says whether the copy asked for now starts with the leader: the switch is on and the format has one.
 */
internal val State.leaderSent: Boolean
  get() = leader && leaderOffered

/**
 * Gives the switch as the options show it: null where the format has no leader.
 */
internal val State.leaderShown: Boolean?
  get() = leader.takeIf { leaderOffered }

/**
 * Gives the length of a copy of [parts], with the leader's two seconds when [leader] is on.
 */
internal fun copyLength(
  parts: List<TapePart>,
  leader: Boolean,
): Duration = TapeLeader.lengthOf(parts.runtime(), leader)

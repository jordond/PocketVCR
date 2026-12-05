package com.pocketvcr.feature.export.ui

import com.pocketvcr.core.model.export.TapeLeader
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.runtime
import kotlin.time.Duration

/**
 * Gives the length of a copy of [parts], with the leader's two seconds when [leader] is on.
 */
internal fun copyLength(
  parts: List<TapePart>,
  leader: Boolean,
): Duration = TapeLeader.lengthOf(parts.runtime(), leader)

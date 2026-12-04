package com.pocketvcr.core.model.export

import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.VhsLook
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Starts a copy as a tape starts: the deck's blue screen with PLAY, before the first video rolls in.
 */
internal object TapeLeader {
  val Length: Duration = 2.seconds

  /**
   * Holds the deck's blue screen as packed ARGB, the form filmstrip takes a colour in.
   */
  const val Color: Int = 0xFF1414B8.toInt()

  /**
   * Says whether [look]'s format has a leader. Only VHS does: the other formats' grades turn the blue grey or tint
   * it, and none of them says PLAY.
   */
  fun applies(look: VhsLook): Boolean = look.format == TapeFormat.Vhs

  /**
   * Gives the length of a copy of [videos] long, with a leader when [leader] is on.
   */
  fun lengthOf(
    videos: Duration,
    leader: Boolean,
  ): Duration = if (leader) videos + Length else videos
}

package com.pocketvcr.core.model.export

import com.pocketvcr.core.model.look.TapeFormat
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Starts a copy as a tape of its format starts, before the first video rolls in: a VHS deck's blue screen, black for
 * Betamax, Hi8 and CCTV, colour bars for Broadcast. Each shows the format's own label. A deck's formats, VHS and
 * Betamax, open on the clunk of PLAY engaging. Its last [SnowLength] is snow that clears, as a deck searches for the
 * picture before it locks.
 */
internal object TapeLeader {
  val Length: Duration = 2.seconds

  /**
   * Holds how much of [Length] is snow. The leader's label is gone by then, as a deck's display clears when the picture
   * arrives.
   */
  val SnowLength: Duration = 400.milliseconds

  /**
   * Holds the VHS deck's blue screen as packed ARGB, the form filmstrip takes a colour in.
   */
  const val Blue: Int = 0xFF1414B8.toInt()

  const val Black: Int = 0xFF000000.toInt()

  /**
   * Gives [format]'s leader. Black is left as it is by every format's grade; VHS has no grade, so its blue stays.
   */
  fun of(format: TapeFormat): Leader =
    when (format) {
      TapeFormat.Vhs -> Leader(Blue, clunk = true)
      TapeFormat.Betamax -> Leader(Black, clunk = true)
      TapeFormat.Hi8, TapeFormat.Cctv -> Leader(Black)
      TapeFormat.Broadcast -> Leader(Black, bars = true)
    }

  /**
   * Gives the length of a copy of [videos] long, with a leader when [leader] is on.
   */
  fun lengthOf(
    videos: Duration,
    leader: Boolean,
  ): Duration = if (leader) videos + Length else videos
}

/**
 * Holds what a format's leader shows: [color] as packed ARGB, and colour bars over it when [bars] is set. [clunk] puts
 * the deck's PLAY clunk at its start.
 */
internal data class Leader(
  val color: Int,
  val bars: Boolean = false,
  val clunk: Boolean = false,
)

package com.pocketvcr.ui.takeover

import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.ui.sleeve.SleeveOrigin

/**
 * Hands a sleeve to the player's takeover. The screen that opens the player [give]s it just before, the navigator
 * keeps it when the player [opened] with the same tape, and the player [take]s it once. A sleeve given for one tape is
 * never handed to a player of another. It is lost with the process, so a restored player has none.
 */
internal class PlayerOrigin {
  private var given: Given? = null
  private var kept: Given? = null

  /**
   * Drops one given before when [sleeve] is null.
   */
  fun give(
    tape: TapeId,
    sleeve: SleeveOrigin?,
  ) {
    given = sleeve?.let { Given(tape, it) }
  }

  fun opened(tape: TapeId) {
    kept = given?.takeIf { it.tape == tape }
    given = null
  }

  /**
   * Drops the given sleeve when the player did not open, as one is already on top. The sleeve kept for that one stays.
   */
  fun refused() {
    given = null
  }

  /**
   * Hands over once. Gives null when there is none, or it was kept for another tape.
   */
  fun take(tape: TapeId): SleeveOrigin? = kept?.takeIf { it.tape == tape }?.sleeve.also { kept = null }

  private data class Given(
    val tape: TapeId,
    val sleeve: SleeveOrigin,
  )
}

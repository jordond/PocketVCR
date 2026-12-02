package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import kotlin.time.Instant

@Immutable
internal data class PlayerTapeState(
  val name: String? = null,
  val madeAt: Instant? = null,
  /**
   * As the tape holds them, before the player knows which play.
   */
  val videos: Int = 0,
  val sleeve: Sleeve = Sleeve.Magenta,
  /**
   * Aspect ratio of the video as recorded (width over height).
   */
  val pictureAspect: Float = PlayerModel.TelevisionAspect,
  val playing: List<PartId> = emptyList(),
  val sizes: Map<PartId, IntSize> = emptyMap(),
)

internal fun PlayerTapeState.inserted(tape: Tape): PlayerTapeState =
  following(tape).copy(madeAt = tape.shotAt, pictureAspect = tape.frame.aspect)

internal fun PlayerTapeState.following(tape: Tape): PlayerTapeState =
  copy(name = tape.name, sleeve = tape.sleeve, videos = tape.parts.size, sizes = tape.sizes())

private fun Tape.sizes(): Map<PartId, IntSize> =
  parts.mapNotNull { part -> part.pictureSize?.let { part.id to it } }.toMap()

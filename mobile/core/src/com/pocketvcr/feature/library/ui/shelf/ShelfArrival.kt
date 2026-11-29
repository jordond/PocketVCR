package com.pocketvcr.feature.library.ui.shelf

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.Incoming
import com.pocketvcr.ui.taping.TapingSession

/**
 * Keeps the sleeve [concealed] until the taping has landed on it, and showing the [picture] the
 * taping carried until it ends, so the two do not differ. It [begins] the taping where it is the
 * Model's incoming tape, ready, and no taping carries it yet.
 */
@Immutable
internal data class ShelfArrival(
  val tape: TapeId,
  val concealed: Boolean,
  val reports: Boolean,
  val picture: ImageBitmap?,
  val begins: Boolean = false,
)

/**
 * Prefers the tape [taping] carries once it is made, then the Model's [incoming] tape, then the one
 * [TapingSession.requested] with no run going.
 */
@Composable
internal fun rememberShelfArrival(
  taping: TapingSession,
  incoming: Incoming?,
): ShelfArrival? {
  val reducedMotion = LocalReducedMotion.current
  val run = taping.run
  val requested = taping.requested
  return remember(run, requested, incoming, reducedMotion) {
    val landing = run?.tape
    val waiting = incoming?.tape ?: requested
    when {
      run != null && landing != null -> {
        ShelfArrival(
          landing,
          concealed = !run.stage.onShelf(reducedMotion),
          reports = true,
          picture = run.print.picture,
        )
      }
      waiting != null -> {
        val ready = incoming?.ready == true
        ShelfArrival(waiting, concealed = true, reports = ready, picture = null, begins = ready)
      }
      else -> {
        null
      }
    }
  }
}

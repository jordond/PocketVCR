package app.bekindrewind.feature.deck.navigation

import androidx.navigation3.runtime.NavKey
import app.bekindrewind.core.domain.tape.VideoRef
import kotlinx.serialization.Serializable

/** Carries the video itself until tapes are stored and a tape id can stand for it. */
@Serializable
internal data class PlayerRoute(
  val video: VideoRef,
) : NavKey

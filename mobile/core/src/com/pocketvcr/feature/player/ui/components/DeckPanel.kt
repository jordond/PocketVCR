package com.pocketvcr.feature.player.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import com.pocketvcr.core.model.deck.DeckButton
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.feature.player.ui.PlayerListTab
import com.pocketvcr.ui.hardware.remote.RemoteControls
import kotlin.time.Duration

@Immutable
internal data class DeckPanel(
  val name: String,
  val sleeve: Sleeve,
  /**
   * Read by the deck's display alone, so a change recomposes nothing else.
   */
  val deckReadout: () -> String,
  val deckStatus: String?,
  val transport: Transport,
  val pending: DeckButton?,
  val loaded: Boolean,
  val exportFraction: Float?,
  val mechanism: MechanismPose,
  val played: () -> Float,
  val runtime: Duration,
  val listTab: PlayerListTab? = null,
  val onDeckBounds: (Rect) -> Unit,
)

@Immutable
internal data class RemotePanel(
  val controls: RemoteControls,
  val open: Boolean,
)

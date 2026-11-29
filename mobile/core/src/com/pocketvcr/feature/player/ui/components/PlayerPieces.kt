package com.pocketvcr.feature.player.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.player.ui.PlayerAction
import com.pocketvcr.feature.player.ui.PlayerListTab
import com.pocketvcr.feature.player.ui.activeButton
import com.pocketvcr.feature.player.ui.transportButton
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.player_list_description
import com.pocketvcr.resources.player_list_tab
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.LocalStacked
import com.pocketvcr.ui.hardware.deck.DeckKeys
import com.pocketvcr.ui.hardware.deck.DeckList
import com.pocketvcr.ui.hardware.deck.DeckTape
import com.pocketvcr.ui.hardware.deck.VcrDeck
import com.pocketvcr.ui.sleeve.color
import dev.stateholder.dispatcher.Dispatcher
import org.jetbrains.compose.resources.stringResource

/**
 * Holds each part as one node that moves between layouts, so a window that changes class, turns or folds neither
 * rebuilds the platform surface under the [picture] nor restarts the deck.
 */
@Stable
internal class PlayerPieces(
  val picture: @Composable (Modifier) -> Unit,
  val television: @Composable (Modifier, MeasuredStance) -> Unit,
  val deck: @Composable (Modifier) -> Unit,
) {
  /**
   * Not state: only a placement reads it.
   */
  var layout: Any? = null
}

@Composable
internal fun rememberPlayerPieces(
  tube: PlayerTube,
  osd: PlayerOsd,
  panel: DeckPanel,
  arrival: PlayerArrival,
  picture: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<PlayerAction>,
): PlayerPieces {
  val currentTube by rememberUpdatedState(tube)
  val currentOsd by rememberUpdatedState(osd)
  val currentPanel by rememberUpdatedState(panel)
  val currentArrival by rememberUpdatedState(arrival)
  val currentPicture by rememberUpdatedState(picture)
  val currentDispatcher by rememberUpdatedState(dispatcher)
  val still by rememberUpdatedState(LocalReducedMotion.current)
  val scope = rememberCoroutineScope()
  return remember(scope) {
    val movingPicture = movableContentOf<Modifier> { currentPicture(it) }
    lateinit var pieces: PlayerPieces
    val televisionTravel = PieceTravel({ pieces.layout }, { still }, scope)
    val deckTravel = PieceTravel({ pieces.layout }, { still }, scope)
    pieces =
      PlayerPieces(
        picture = movingPicture,
        television =
          movableContentOf { modifier, measured ->
            PlayerTelevision(
              tube = currentTube,
              osd = currentOsd,
              measured = measured,
              arrival = currentArrival,
              picture = movingPicture,
              dispatcher = currentDispatcher,
              modifier = modifier.travels(televisionTravel),
            )
          },
        deck =
          movableContentOf { modifier ->
            PlayerDeck(currentPanel, currentDispatcher, modifier.travels(deckTravel))
          },
      )
    pieces
  }
}

@Composable
private fun PlayerDeck(
  panel: DeckPanel,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  // Joined to the television over it, the deck is as wide as it and throws the same shadow.
  val joined = LocalHardwareSet.current.joined && LocalStacked.current
  val elevation = if (joined) Theme.elevation.lg else Theme.elevation.md
  VcrDeck(
    readout = panel.deckReadout,
    modifier =
      modifier
        .padding(end = elevation)
        .onGloballyPositioned { panel.onDeckBounds(it.boundsInRoot()) },
    tape =
      DeckTape(
        label = panel.name,
        sleeveColor = panel.sleeve.color,
        played = panel.played,
        runtime = panel.runtime,
        reels = panel.mechanism.reels,
      ).takeIf { panel.transport != Transport.Empty },
    lid = panel.mechanism.lid,
    elevation = elevation,
    status = panel.deckStatus,
    keys = rememberDeckKeys(panel, dispatcher),
    list = rememberDeckList(panel.listTab, dispatcher),
    clockUnset = panel.transport == Transport.Empty,
  )
}

@Composable
internal fun rememberDeckKeys(
  panel: DeckPanel,
  dispatcher: Dispatcher<PlayerAction>,
): DeckKeys =
  remember(panel.transport, panel.pending, dispatcher) {
    DeckKeys(
      onCommand = { button -> dispatcher(PlayerAction.Press(button)) },
      onEject = { dispatcher(PlayerAction.Eject) },
      active = panel.transport.activeButton,
      pending = panel.pending?.transportButton,
      playing = panel.transport == Transport.Playing,
      enabled = panel.transport != Transport.Empty,
      onHold = { button, held -> dispatcher(PlayerAction.Hold(button, held)) },
    )
  }

@Composable
private fun rememberDeckList(
  tab: PlayerListTab?,
  dispatcher: Dispatcher<PlayerAction>,
): DeckList? {
  if (tab == null) return null
  val label = stringResource(Res.string.player_list_tab, tab.number, tab.of)
  val description = stringResource(Res.string.player_list_description, tab.number, tab.of)
  return remember(tab, label, description, dispatcher) {
    DeckList(label, description, onOpen = { dispatcher(PlayerAction.OpenList(true)) })
  }
}

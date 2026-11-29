package com.pocketvcr.navigation

import com.pocketvcr.core.model.tape.TapeId
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("com.pocketvcr.feature.deck.navigation.PlayerRoute")
internal data class PlayerRoute(
  val tape: TapeId,
  val entry: PlayerEntry = PlayerEntry.FromShelf,
) : Route

package com.pocketvcr.feature.deck.navigation

import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.ui.navigation.PlayerEntry
import kotlinx.serialization.Serializable

@Serializable
internal data class PlayerRoute(
  val tape: TapeId,
  val entry: PlayerEntry = PlayerEntry.FromShelf,
) : NavKey

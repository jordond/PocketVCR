package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StorePrices

@Immutable
internal data class PlayerStoreState(
  val standing: Standing = Standing(),
  val selling: Set<Pack> = emptySet(),
  val storeOpen: Boolean = false,
  val prices: StorePrices? = null,
  val deck: DeckStyle = DeckStyle.Rental,
)

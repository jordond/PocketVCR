package com.pocketvcr.core.model.deck

import androidx.compose.runtime.Immutable

@Immutable
internal data class DeckSettings(
  val autoPlay: Boolean = true,
  val autoRewind: Boolean = true,
)

package com.pocketvcr.core.model.config

import androidx.compose.runtime.Immutable

@Immutable
internal data class DisplayReading(
  val store: StoreDisplay,
  val facts: DisplayFacts,
  val seen: Set<PromoId>,
)

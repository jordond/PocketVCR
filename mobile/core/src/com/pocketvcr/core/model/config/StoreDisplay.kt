package com.pocketvcr.core.model.config

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
internal data class StoreDisplay(
  // By `Placement.key`. A placement missing here keeps the app's default for it.
  @Serializable(with = PlacementsSerializer::class) val placements: Map<String, PlacementConfig> = emptyMap(),
  // In priority order: for a placement, the first that survives the app's checks wins.
  @Serializable(with = PromosSerializer::class) val promos: List<Promo> = emptyList(),
  // Store targets in the order the store's own screen highlights them. Carried, and no screen draws them.
  @Serializable(with = TargetsSerializer::class) val featured: List<String> = emptyList(),
)

@Immutable
@Serializable
internal data class PlacementConfig(
  val enabled: Boolean = true,
  // Read by its placement alone, which names the styles it knows.
  val style: String? = null,
)

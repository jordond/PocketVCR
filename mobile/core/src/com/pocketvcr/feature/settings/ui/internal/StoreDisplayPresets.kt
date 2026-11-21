package com.pocketvcr.feature.settings.ui.internal

import com.pocketvcr.core.domain.config.Audience
import com.pocketvcr.core.domain.config.Placement
import com.pocketvcr.core.domain.config.PlacementConfig
import com.pocketvcr.core.domain.config.Promo
import com.pocketvcr.core.domain.config.PromoId
import com.pocketvcr.core.domain.config.PromoTag
import com.pocketvcr.core.domain.config.RemoteConfig
import com.pocketvcr.core.domain.config.StoreDisplay
import com.pocketvcr.core.domain.config.StoreTarget
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.store.Pack

/** The display documents a development build can preview without a backend (screens.md section 10j). */
internal enum class StoreDisplayPreset { Default, PackFlyer, CopyOfferOwnTheStore, EverythingOff }

internal object StoreDisplayPresets {
  val FlyerPromo = PromoId("preview-pack-flyer")
  val CopyOfferPromo = PromoId("preview-copy-offer")

  /**
   * The document [preset] puts in place of the repository's, or null for the repository's own.
   * The flyer is for a pack this build sells, one [standing] does not own where there is one, so
   * that it shows.
   */
  fun config(
    preset: StoreDisplayPreset,
    stocked: Set<Pack>,
    standing: Standing,
  ): RemoteConfig? =
    when (preset) {
      StoreDisplayPreset.Default -> null
      StoreDisplayPreset.PackFlyer -> packFlyer(stocked, standing)
      StoreDisplayPreset.CopyOfferOwnTheStore -> copyOffer()
      StoreDisplayPreset.EverythingOff -> everythingOff()
    }

  private fun packFlyer(
    stocked: Set<Pack>,
    standing: Standing,
  ): RemoteConfig {
    val sold = stocked.filter { !it.included }
    val pack = sold.firstOrNull { !standing.owns(it) } ?: sold.firstOrNull()
    val promos =
      listOfNotNull(
        pack?.let {
          Promo(
            id = FlyerPromo,
            target = StoreTarget.OfPack(it).text,
            placements = listOf(Placement.ShelfFlyer.key, Placement.ShelfButton.key),
            tag = PromoTag.New.key,
          )
        },
      )
    return RemoteConfig(store = StoreDisplay(promos = promos))
  }

  private fun copyOffer(): RemoteConfig =
    RemoteConfig(
      store =
        StoreDisplay(
          promos =
            listOf(
              Promo(
                id = CopyOfferPromo,
                target = StoreTarget.OwnTheStore.text,
                placements = listOf(Placement.CopyReady.key),
                audience = Audience.Member.key,
              ),
            ),
        ),
    )

  private fun everythingOff(): RemoteConfig =
    RemoteConfig(
      store = StoreDisplay(placements = Placement.entries.associate { it.key to PlacementConfig(enabled = false) }),
    )
}

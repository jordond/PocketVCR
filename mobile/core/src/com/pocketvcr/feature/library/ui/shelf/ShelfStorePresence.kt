package com.pocketvcr.feature.library.ui.shelf

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.config.StoreDisplayRepository
import com.pocketvcr.core.domain.config.ReadDisplay
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.StoreDoor
import com.pocketvcr.core.model.config.Placement
import com.pocketvcr.core.model.config.PromoId
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

private val Log = Logger.withTag("ShelfStorePresence")

private val FlyerPlacement = Placement.ShelfFlyer.key

/**
 * Reads the display config on each visit. A flyer whose close button could not keep it put away
 * shows again, and the failure is said with [sayFailed].
 */
@AssistedInject
internal class ShelfStorePresence(
  @Assisted private val scope: CoroutineScope,
  @Assisted private val sayFailed: () -> Unit,
  readDisplay: ReadDisplay,
  private val storeDisplay: StoreDisplayRepository,
  private val analytics: Analytics,
) {
  // Put away or followed on this visit, so the next flyer waits for the next visit.
  private val flyerHeld = MutableStateFlow(false)

  // Counts the put-aways, so a failed write lets go of its own hold and not of one made after it.
  private var holds = 0

  // Each promo is counted as shown once a visit.
  private var flyerCounted: PromoId? = null

  // The clock is read again on each visit, so a promo that started or ended since is followed.
  private val visits = MutableStateFlow(0)

  val store: Flow<ShelfStore> =
    combine(readDisplay(visits.map {}), flyerHeld) { reading, held ->
      val store = reading?.store?.onShelf(reading.facts, reading.seen) ?: ShelfStore(button = null, flyer = null)
      if (held) store.copy(flyer = null) else store
    }.distinctUntilChanged()

  fun visit() {
    flyerCounted = null
    flyerHeld.value = false
    visits.update { it + 1 }
  }

  fun shown(flyer: PromoFlyer) {
    if (flyer.promo == flyerCounted) return
    flyerCounted = flyer.promo
    analytics.track(AnalyticsEvent.PromoShown(flyer.promo.value, FlyerPlacement))
  }

  /**
   * Puts [flyer] away unless its promo keeps it until the item is bought.
   */
  fun open(flyer: PromoFlyer) {
    analytics.track(AnalyticsEvent.PromoTapped(flyer.promo.value, FlyerPlacement))
    storeOpened(StoreDoor.Flyer)
    if (!flyer.keepAfterTap) putAway(flyer)
  }

  fun dismiss(flyer: PromoFlyer) {
    if (!flyer.dismissible) return
    analytics.track(AnalyticsEvent.PromoPutAway(flyer.promo.value, FlyerPlacement))
    val hold = hold()
    val failed = {
      if (hold == holds) flyerHeld.value = false
      sayFailed()
    }
    scope.launchReporting(Log, "Could not put the flyer away", onFailure = failed) { storeDisplay.dismiss(flyer.promo) }
  }

  fun storeOpened(door: StoreDoor) {
    analytics.track(AnalyticsEvent.StoreOpened(door))
  }

  private fun putAway(flyer: PromoFlyer) {
    hold()
    scope.launchReporting(Log, "Could not put the flyer away") { storeDisplay.dismiss(flyer.promo) }
  }

  private fun hold(): Int {
    flyerHeld.value = true
    return ++holds
  }

  @AssistedFactory
  fun interface Factory {
    fun create(
      scope: CoroutineScope,
      sayFailed: () -> Unit,
    ): ShelfStorePresence
  }
}

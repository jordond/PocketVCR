package com.pocketvcr.core.domain.config

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** The document's store display and what the device knows to resolve its placements by, read together. */
@Immutable
data class DisplayReading(
  val store: StoreDisplay,
  val facts: DisplayFacts,
  /** Promos whose "New" tag on the shelf's store button has been cleared. */
  val seen: Set<PromoId>,
)

/**
 * What every placement is resolved from: the document, what the device kept, the standing, the
 * store's prices and the clock.
 */
interface ReadDisplay {
  /**
   * Null until the document, what the device kept and the stored standing have all been read, so
   * that nothing is drawn at launch that then goes and moves what is under it. The clock is read
   * again on every value of [again], so a promo whose window has opened or closed since is followed.
   */
  operator fun invoke(again: Flow<Any?> = flowOf(Unit)): Flow<DisplayReading?>
}

/**
 * A page of the store was opened, from anywhere, which takes "New" off the shelf's store button
 * for good. It waits for what [ReadDisplay] waits for, so a page opened at launch still counts.
 */
interface SeeStore {
  suspend operator fun invoke()
}

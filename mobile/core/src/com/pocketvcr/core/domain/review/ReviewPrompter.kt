package com.pocketvcr.core.domain.review

import kotlinx.coroutines.flow.Flow

/**
 * Asks the store for a rating after a kept copy, once the export screen is left. The ask is
 * never made from a button: the Settings row that rates the app opens the store listing.
 */
interface ReviewPrompter {
  /**
   * One for each time the store should be asked. A request is dropped when nothing collects it, so
   * the app's root collects it only while the app is in front, and calls [onAsked] once it has asked.
   */
  val requests: Flow<Unit>

  /**
   * A copy was saved to the gallery or to a file. A share is not one: nothing says what became of
   * it. A save that reports after the export screen was left ([onScreen] false) is counted but
   * makes no prompt ready, since the user is already elsewhere.
   */
  fun onCopySaved(onScreen: Boolean)

  /** The export screen was left. A prompt the last save made ready is requested now. */
  fun onExportClosed()

  /** Something was bought. No ask follows until the next launch, so a rating is never asked for right after a payment. */
  fun onPurchased()

  /** The store was asked for the last request. Only now is the prompt spent and counted. */
  fun onAsked()

  /** A UI automation run is never asked: the dialog would block the flow. */
  fun setAutomation(on: Boolean)
}

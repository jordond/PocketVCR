package com.pocketvcr.core.domain.review

import kotlinx.coroutines.flow.Flow

/**
 * Asks the store for a rating after a kept copy, once the export screen is left. The ask is
 * never made from a button: the Settings row that rates the app opens the store listing.
 */
interface ReviewPrompter {
  /** One for each time the store should be asked. The app's root collects it, so it outlives the export screen. */
  val requests: Flow<Unit>

  /** A copy was saved to the gallery or to a file. A share is not one: nothing says what became of it. */
  fun onCopySaved()

  /** The export screen was left. A prompt the last save made ready is asked for now. */
  fun onExportClosed()

  /** An export failed or the standing changed: nothing is asked for until the next launch. */
  fun holdOffThisSession()

  /** A UI automation run is never asked: the dialog would block the flow. */
  fun setAutomation(on: Boolean)
}

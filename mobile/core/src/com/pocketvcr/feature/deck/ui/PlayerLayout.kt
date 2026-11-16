package com.pocketvcr.feature.deck.ui

import com.pocketvcr.ui.locals.WindowClass
import com.pocketvcr.ui.locals.WindowPosture

/** The layouts of design-system.md section 8. */
internal enum class PlayerLayout {
  /** The picture alone, which the user chose. */
  Fullscreen,

  /** The picture over a fold that lies across the window, and the deck and controls under it. */
  Tabletop,

  /** The television beside a pane with the deck, on an expanded window that is wider than tall. */
  TwoPane,

  /** The television over the deck in its wide arrangement, on a large window that is taller than wide. */
  Medium,

  /** The television beside a narrow column, on a phone on its side. */
  Landscape,

  /** The television over the deck, on a phone. */
  Portrait,
}

/**
 * The layout for a [window], which is [widerThanTall] or not. The layout follows the window and
 * never the device: a window with the phone's measures gets the phone's two layouts wherever it is.
 * A medium window that is wider than tall has no room for the television over a deck that spans
 * it, so it gets the phone's layout for a screen on its side. An expanded window that is taller
 * than wide, as an unfolded foldable and a large tablet upright are, has more room for the
 * television over the deck than beside it. Half open with the fold standing up it keeps the two
 * panes, which are then on either side of the fold.
 */
internal fun playerLayout(
  fullscreen: Boolean,
  window: WindowClass,
  widerThanTall: Boolean,
): PlayerLayout =
  when {
    fullscreen -> PlayerLayout.Fullscreen
    window.posture == WindowPosture.Tabletop && window.fold != null -> PlayerLayout.Tabletop
    window.twoPane && (widerThanTall || window.posture == WindowPosture.Book) -> PlayerLayout.TwoPane
    window.large && !widerThanTall -> PlayerLayout.Medium
    widerThanTall -> PlayerLayout.Landscape
    else -> PlayerLayout.Portrait
  }

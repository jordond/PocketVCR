package com.pocketvcr.feature.library.ui.grid

/**
 * Holds the cells until the effect that starts the taping takes them. A tap, the bar and the picker
 * each set them before asking the Model, so cells no taping took are never read.
 */
internal class PendingCells {
  private var origins: List<CellOrigin?> = emptyList()

  fun set(cells: List<CellOrigin?>) {
    origins = cells
  }

  fun take(): List<CellOrigin?> = origins.also { origins = emptyList() }
}

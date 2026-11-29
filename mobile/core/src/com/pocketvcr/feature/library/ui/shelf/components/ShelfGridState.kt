package com.pocketvcr.feature.library.ui.shelf.components

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
internal fun rememberShelfGridState(shelf: ShelfTapes): LazyGridState {
  val gridState = rememberLazyGridState()
  val tapes = shelf.tapes
  ResetOnNewOrder(shelf.order) { gridState.requestScrollToItem(0) }
  ShowArrivingFlyer(shelf.flyer != null, gridState)
  val before = shelf.itemsBeforeTapes
  val slot =
    remember(shelf.arrival?.tape, tapes, before) {
      tapes.indexOfFirst { it.id == shelf.arrival?.tape }.let { if (it < 0) it else it + before }
    }
  ScrollToArrival(
    index = slot,
    count = { gridState.layoutInfo.totalItemsCount },
    showsWhole = gridState::showsWhole,
    scrollTo = { gridState.scrollToItem(it) },
  )
  return gridState
}

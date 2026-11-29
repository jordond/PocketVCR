package com.pocketvcr.feature.library.ui.shelf

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.model.tape.shelf.sortedFor
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.Phase
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.State
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Log = Logger.withTag("ShelfReading")

internal class ShelfReading(
  private val scope: CoroutineScope,
  private val repository: TapeRepository,
  private val settings: SettingsRepository,
  private val adding: ShelfAdds,
  private val labelPictures: LabelPictureCache,
  private val losses: ShelfLosses,
  private val updateState: ((State) -> State) -> Unit,
  private val updateShelf: ((State) -> State) -> Unit,
) {
  private var loading: Job? = null

  fun load() {
    loading?.cancel()
    updateState { it.copy(phase = Phase.Loading, slow = false) }
    loading =
      scope.launch {
        launch {
          delay(ShelfModel.SpinnerDelay)
          updateState { it.copy(slow = true) }
        }
        val orders = settings.settings.map { it.shelfOrder }.distinctUntilChanged()
        combine(repository.tapes, orders) { tapes, order -> order to tapes.sortedFor(order) }
          .catch { failure ->
            Log.w(failure) { "Could not read the shelf" }
            updateState { it.copy(phase = Phase.Failed) }
          }.collect { (order, tapes) ->
            updateShelf { it.loaded(order, tapes, adding.expecting) }
            labelPictures.show(tapes)
            losses.check(tapes.flatMap { tape -> tape.parts.map { it.video } }.toSet())
          }
      }
  }
}

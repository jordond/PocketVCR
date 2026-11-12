package app.bekindrewind.feature.library.ui

import androidx.compose.runtime.Immutable
import app.bekindrewind.core.domain.tape.TapeId

@Immutable
internal sealed interface ShelfAction {
  data object AddVideo : ShelfAction

  data object OpenSettings : ShelfAction

  data object OpenGallery : ShelfAction

  data class Play(
    val id: TapeId,
  ) : ShelfAction

  data class OpenActions(
    val id: TapeId,
  ) : ShelfAction

  data object CloseActions : ShelfAction

  data class Remove(
    val id: TapeId,
  ) : ShelfAction

  data object Retry : ShelfAction
}

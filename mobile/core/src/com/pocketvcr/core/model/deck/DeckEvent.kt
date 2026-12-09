package com.pocketvcr.core.model.deck

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.media.MediaError

internal enum class DeckDirection {
  Forward,
  Backward,
}

/**
 * Marks a mechanical moment. Sound and haptics follow these and not button presses.
 */
@Immutable
internal sealed interface DeckEvent {
  data object Inserted : DeckEvent

  /**
   * The cassette has dropped into the well. The lid has yet to shut.
   */
  data object Landed : DeckEvent

  /**
   * The cassette is in and the lid is shut. Threading begins.
   */
  data object Seated : DeckEvent

  data object Threaded : DeckEvent

  data object PlayEngaged : DeckEvent

  data object Paused : DeckEvent

  data class SearchStarted(
    val direction: DeckDirection,
  ) : DeckEvent

  data object SearchEnded : DeckEvent

  data object Stopped : DeckEvent

  data class WindStarted(
    val direction: DeckDirection,
  ) : DeckEvent

  data object WindEnded : DeckEvent

  /**
   * Marks an index wind reaching the mark of video [part], counting from 0. It takes the place of the tape-end
   * events after [WindEnded].
   */
  data class Index(
    val part: Int,
    // Play follows at once, so the play that comes next is part of this event and not a new one.
    val thenPlay: Boolean,
  ) : DeckEvent

  data object TapeEnd : DeckEvent

  data object TapeStart : DeckEvent

  data object EjectStarted : DeckEvent

  data object Ejected : DeckEvent

  /**
   * A loaded tape stopped playing. A tape that fails to load answers its insert instead.
   */
  data class Failed(
    val error: MediaError,
  ) : DeckEvent
}

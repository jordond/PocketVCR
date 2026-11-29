package com.pocketvcr.core.domain.deck.transport

import com.pocketvcr.core.model.deck.DeckDirection
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.play.PartToPlay
import kotlinx.coroutines.CompletableDeferred

internal sealed interface DeckCommand {
  val isButton: Boolean
    get() = true

  /**
   * Follows the button that began the search.
   */
  val modifiesSearch: Boolean
    get() = false

  /**
   * With [holdPlay] the deck stays stopped once it is threaded, whatever the setting.
   */
  class Insert(
    val parts: List<PartToPlay>,
    val frame: PictureRatio,
    val look: VhsLook,
    val startAt: Int,
    val done: CompletableDeferred<MediaError?>,
    val holdPlay: Boolean = false,
  ) : DeckCommand {
    override val isButton = false
  }

  class Index(
    val request: IndexRequest,
  ) : DeckCommand

  data object Play : DeckCommand

  data object Pause : DeckCommand

  data object Stop : DeckCommand

  /**
   * Wins over a button pressed before it, as a button does, so a play that was pressed is not carried out unseen.
   */
  data object StandBy : DeckCommand

  class Shuttle(
    val direction: DeckDirection,
  ) : DeckCommand

  class HoldSearch(
    val held: Boolean,
  ) : DeckCommand {
    override val isButton = false
    override val modifiesSearch = true
  }

  data object ReleaseSearch : DeckCommand {
    override val isButton = false
    override val modifiesSearch = true
  }

  class Eject(
    val done: CompletableDeferred<Unit>,
  ) : DeckCommand {
    val alsoDone = mutableListOf<CompletableDeferred<Unit>>()
  }
}

/**
 * Keeps the last button pressed during a transition (vcr-spec rule 8), except that eject is always carried out (rule
 * 7). A hold or release of the search that came after that button belongs to it and is carried out after it: a button
 * held down sends its press and its hold together, and the hold must not be lost while the press settles.
 */
internal fun List<DeckCommand>.lastWins(): List<DeckCommand> {
  val chosen =
    lastOrNull { it is DeckCommand.Eject }
      ?: lastOrNull { it.isButton }
      ?: return this
  filter { it !== chosen }.forEach { dropped ->
    when (dropped) {
      is DeckCommand.Insert -> dropped.done.complete(MediaError.Busy)
      is DeckCommand.Eject -> (chosen as DeckCommand.Eject).alsoDone += dropped.done
      else -> Unit
    }
  }
  if (chosen is DeckCommand.Eject) return listOf(chosen)
  return listOf(chosen) + drop(indexOf(chosen) + 1).filter { it.modifiesSearch }
}

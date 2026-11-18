package com.pocketvcr.feature.deck.ui

import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.deck.videoUnder
import com.pocketvcr.core.domain.tape.FrameGrid
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.marks
import com.pocketvcr.feature.library.ui.contents.sheetEntries
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration

/** The list of what is on the tape, over the deck: opening it, choosing a video in it, and trimming one. */
internal class PlayerListControls(
  private val contents: PlayerContents,
  private val deck: Deck,
  private val state: StateFlow<PlayerModel.State>,
  private val update: ((PlayerModel.State) -> PlayerModel.State) -> Unit,
  private val handed: () -> List<TapePart>,
  private val tapeId: () -> TapeId?,
  /** The player's own position on the tape, which the deck's counter is a tick or more behind. */
  private val position: () -> Duration,
  private val showControls: () -> Unit,
  private val ejectThen: (PlayerModel.Event) -> Unit,
) {
  fun close() {
    contents.open(false)
    update { it.copy(list = contents.state.value) }
  }

  /** The list opens when the tape holds several videos, whether or not they all play, and not counting a video that failed to be added. It is never out together with the remote or the picture controls. */
  fun open(open: Boolean) {
    val shown = open && sheetEntries(state.value.list.rows).size > 1
    update { it.copy(pictureControls = it.pictureControls && !shown, remote = it.remote && !shown) }
    contents.open(shown)
    update { it.copy(list = contents.state.value) }
  }

  /** A tap on a video of the list winds the deck to it and closes the list. A video that does not play does nothing. */
  fun choose(part: PartId) {
    val index = state.value.playing.indexOf(part)
    if (index < 0) return
    close()
    showControls()
    deck.index(index)
  }

  /**
   * "Trim" on a video of the list: the tape comes out, and the trim screen opens on that video at the
   * place the playhead is in it. When the playhead is in another video there is no such place, and the
   * screen is told none. A video that does not play has no trim.
   *
   * The place is the frame on screen, so with a picture up it is read from the player: the counter is
   * floored to its tick and is not read again on pause. With none, the counter is where the tape rests.
   * At the end of the tape the picture is the last frame of the last video, so that is its place.
   */
  fun trim(part: PartId) {
    val id = tapeId() ?: return
    if (contents.row(part)?.canTrim != true) return
    val index = handed().indexOfFirst { it.id == part }
    if (index < 0) return
    val shown = handed()[index]
    val marks = handed().marks()
    val current = deck.state.value
    val playhead = if (current.transport.showsPicture) position() else current.counter
    val lastFrame = (shown.length - FrameGrid.Frame).coerceAtLeast(Duration.ZERO)
    val into = (playhead - marks[index]).coerceIn(Duration.ZERO, lastFrame)
    val under = into.takeIf { marks.videoUnder(playhead) == index }
    ejectThen(PlayerModel.Event.OpenTrim(id, part, under?.let { (shown.from ?: Duration.ZERO) + it }))
  }
}

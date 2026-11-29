package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.model.deck.videoUnder
import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.marks
import com.pocketvcr.ui.contents.sheetEntries
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration

internal class PlayerListControls(
  private val contents: PlayerContents,
  private val deck: Deck,
  private val state: StateFlow<PlayerModel.State>,
  private val updateChrome: ((PlayerChromeState) -> PlayerChromeState) -> Unit,
  private val updateList: ((PlayerContents.State) -> PlayerContents.State) -> Unit,
  private val tapeId: () -> TapeId?,
  // The deck's counter is a tick or more behind this.
  private val position: () -> Duration,
  private val showControls: () -> Unit,
  private val ejectThen: (PlayerModel.Event) -> Unit,
) {
  fun close() {
    contents.open(false)
    updateList { contents.state.value }
  }

  fun open(open: Boolean) {
    val shown = open && sheetEntries(state.value.list.rows).size > 1
    updateChrome { it.copy(pictureControls = it.pictureControls && !shown, remote = it.remote && !shown) }
    contents.open(shown)
    updateList { contents.state.value }
  }

  fun choose(part: PartId) {
    val index =
      state.value.tape.playing
        .indexOf(part)
    if (index < 0) return
    close()
    showControls()
    deck.index(index)
  }

  /**
   * The place is the frame on screen. With a picture up it is read from the player, since the counter is floored to its
   * tick and is not read again on pause. At the end of the tape it is the last frame of the last video. With the
   * playhead in another video the screen is told no place.
   */
  fun trim(part: PartId) {
    val id = tapeId() ?: return
    if (contents.row(part)?.canTrim != true) return
    val handed = contents.handed
    val index = handed.indexOfFirst { it.id == part }
    if (index < 0) return
    val shown = handed[index]
    val marks = handed.marks()
    val current = deck.state.value
    val playhead = if (current.transport.showsPicture) position() else current.counter
    val lastFrame = (shown.length - FrameGrid.Frame).coerceAtLeast(Duration.ZERO)
    val into = (playhead - marks[index]).coerceIn(Duration.ZERO, lastFrame)
    val under = into.takeIf { marks.videoUnder(playhead) == index }
    ejectThen(PlayerModel.Event.OpenTrim(id, part, under?.let { (shown.from ?: Duration.ZERO) + it }))
  }
}

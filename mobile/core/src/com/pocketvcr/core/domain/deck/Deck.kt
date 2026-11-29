package com.pocketvcr.core.domain.deck

import com.pocketvcr.core.model.deck.DeckEvent
import com.pocketvcr.core.model.deck.DeckState
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.play.PartToPlay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Runs the transport state machine of docs/specs/vcr.md. A transition between modes takes time and cannot be
 * interrupted.
 */
internal interface Deck {
  val state: StateFlow<DeckState>
  val events: Flow<DeckEvent>

  /**
   * Loads a tape into an empty deck. [parts] are the videos that play, in order, so the deck numbers them 1 to n and
   * knows nothing of those that are gone. Returns null once it is threaded.
   *
   * The tape goes in at the index mark of video [startAt], counting from 0, before any play begins, so a tape put back
   * at a video never plays the start of the first. Whether it then plays is the setting's, as for any tape. When it
   * does not, the deck stays stopped at the mark. With [holdPlay] it stays stopped whatever the setting, for a player
   * that plays it once the head of the tape has been shown.
   */
  suspend fun insert(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    look: VhsLook,
    startAt: Int = 0,
    holdPlay: Boolean = false,
  ): MediaError?

  fun play()

  /**
   * Pauses play or search. From pause it resumes play.
   */
  fun pause()

  fun stop()

  /**
   * Leaves nothing running for a screen going out of sight: play and picture search pause, and a wind runs on to where
   * it was going and rests there, so a play that was waiting on it does not start unseen. A deck in any other mode is
   * left as it is. It goes on standing by until a transport button is pressed, a video is asked for with [index], the
   * tape is ejected or [endStandBy] is called: a tape that is loading, or is loaded meanwhile, stays stopped whatever
   * the setting says. A search key let go is no press, since a finger is lifted when the screen goes too. A stand-by
   * ended before the deck came to it is not carried out.
   */
  fun standBy()

  fun endStandBy()

  /**
   * Picture search in play, one frame forward in pause, full-speed winding from stop.
   */
  fun fastForward()

  /**
   * Picture search in play, one frame back in pause, full-speed winding from stop.
   */
  fun rewind()

  /**
   * Runs picture search at its faster speed while [held].
   */
  fun holdSearch(held: Boolean)

  fun releaseSearch()

  /**
   * Winds to the next index mark and plays from there. Does nothing on a tape of one video.
   */
  fun indexForward()

  fun indexBack()

  /**
   * [to] counts from 0.
   */
  fun index(to: Int)

  fun setLook(look: VhsLook)

  /**
   * Moves where [part]'s crop is cut from, [at] running from 0 to 1.
   */
  fun setCropAt(
    part: PartId,
    at: Float,
  )

  /**
   * Crops the picture on screen to the tube's [ratio], or to nothing when it is null: the ZOOM key. It belongs to the
   * television, so it stays from tape to tape and never reaches a copy.
   */
  fun setScreenCrop(ratio: PictureRatio?)

  /**
   * Stops if needed. Returns once the deck is empty.
   */
  suspend fun eject()
}

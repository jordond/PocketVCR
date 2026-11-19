package com.pocketvcr.feature.deck.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.deck.DeckFeedback
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.membership.allows
import com.pocketvcr.core.domain.store.PackChoice
import com.pocketvcr.core.domain.store.packChoices
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.ui.components.TransportButton
import com.pocketvcr.ui.components.contents.sheetEntries
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

internal val SaveDelay = 500.milliseconds

internal val TransportButton.search: Transport?
  get() =
    when (this) {
      TransportButton.FastForward -> Transport.Cue
      TransportButton.Rewind -> Transport.Review
      TransportButton.PlayPause -> null
    }

/** Which video is playing, counting from 1, out of those that play: what the deck's display and fullscreen's list key say. */
@Immutable
internal data class PlayerListTab(
  val number: Int,
  val of: Int,
)

/**
 * What the remote's index keys say: the number of the video the deck is at, or winds to, counting
 * from 1, and whether the tape has another video to wind to.
 */
@Immutable
internal data class RemoteIndex(
  val number: Int,
  val live: Boolean,
)

/** A held rewind or fast forward, and whether the hold is what began the search. */
internal class SearchHold(
  val beganSearch: Boolean,
)

/**
 * Saves the tape's look. Saves run one after another in the application scope so that they finish
 * even when the screen has gone, and a look being dragged is saved once it has rested.
 */
internal class LookSaver(
  private val scope: CoroutineScope,
  private val appScope: CoroutineScope,
  private val repository: TapeRepository,
) {
  var tape: TapeId? = null
  private var unsaved: VhsLook? = null
  private var timer: Job? = null
  private var saving: Job? = null

  fun save(
    id: TapeId,
    look: VhsLook,
  ) {
    val before = saving
    saving =
      appScope.launch {
        before?.join()
        repository.setLook(id, look)
      }
  }

  fun change(look: VhsLook) {
    if (tape == null) return
    unsaved = look
    timer?.cancel()
    timer =
      scope.launch {
        delay(SaveDelay)
        flush()
      }
  }

  fun flush() {
    timer?.cancel()
    val look = unsaved ?: return
    unsaved = null
    tape?.let { save(it, look) }
  }

  suspend fun settle() {
    saving?.join()
  }
}

/** Leaves nothing running on the deck, then cuts the sound that did not end with it. */
internal fun Deck.standByThenQuiet(feedback: DeckFeedback) {
  standBy()
  feedback.quiet()
}

/** The formats to pick from. One that is not usable opens its pack's page. */
internal val PlayerModel.State.formats: List<PackChoice<TapeFormat>>
  get() = packChoices(TapeFormat.entries, TapeFormat::pack, look.format, standing, selling, prices)

/**
 * The shapes that are the card's. The shape the tape already has is never one of them, so a
 * tape that was cropped before a refund keeps its shape.
 */
internal val PlayerModel.State.lockedShapes: Set<PictureShape>
  get() = PictureShape.entries.filterTo(mutableSetOf()) { !standing.allows(it) && it != look.shape }

/** The width of the picture as it is shown over its height: a cropped picture is the shape it was cropped to. */
internal val PlayerModel.State.shownAspect: Float
  get() = look.shape.crop?.aspect ?: pictureAspect

internal val PlayerModel.State.osdShown: Boolean
  get() = osdVisible || (osdAlways && transport != Transport.Empty)

/**
 * The deck's display and fullscreen name which video is playing, among those that play, and open
 * the list. They show when the tape holds several videos, so a tape whose others failed still says so.
 */
internal val PlayerModel.State.listTab: PlayerListTab?
  get() =
    if (sheetEntries(list.rows).size > 1 &&
      playing.isNotEmpty() &&
      transport.loaded
    ) {
      PlayerListTab(partNumber, videoCount)
    } else {
      null
    }

/**
 * How many videos the tape has that the deck can wind between: those that play once the player
 * has been handed them, and until then the tape's own count. The deck's display tab and the
 * remote's index keys both go by it.
 */
internal val PlayerModel.State.videoCount: Int
  get() = if (playing.isNotEmpty()) playing.size else videos

/** The number of the video under the counter, counting from 1, which stays among the videos there are. */
internal val PlayerModel.State.partNumber: Int
  get() = part.coerceIn(0, (videoCount - 1).coerceAtLeast(0)) + 1

/**
 * What the remote's index keys say. They are dead only for a tape of one, also while the tape is
 * not in yet: an unloaded tape of several shows them live, with the tape's count, and the remote
 * itself is disabled until the deck is loaded.
 */
internal val PlayerModel.State.remoteIndex: RemoteIndex
  get() =
    RemoteIndex(
      number = indexTarget?.plus(1) ?: partNumber,
      live = videoCount != 1,
    )

internal val PlayerModel.State.playingPart: PartId?
  get() = playing.getOrNull(part)

/**
 * How far the player has got with its one tape, which only ever moves on: the takeover covers it
 * from [Begun], only the first insert counts, and from [Leaving] it takes nothing more before
 * its deck session is [Closed]. A player that is cleared closes without leaving.
 */
internal enum class PlayerLifecycle {
  Idle,
  Begun,
  Inserted,
  Leaving,
  Closed,
  ;

  val leaving: Boolean
    get() = this >= Leaving
}

package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.deck.DeckFeedback
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.store.PackChoice
import com.pocketvcr.core.model.store.packChoices
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.ui.contents.sheetEntries

internal fun Deck.standByThenQuiet(feedback: DeckFeedback) {
  standBy()
  feedback.quiet()
}

internal val PlayerModel.State.formats: List<PackChoice<TapeFormat>>
  get() =
    packChoices(
      TapeFormat.entries,
      TapeFormat::pack,
      look.format,
      store.standing,
      store.storeOpen,
      store.selling,
      store.prices,
    )

internal val PlayerModel.State.decks: List<PackChoice<DeckStyle>>
  get() =
    packChoices(
      DeckStyle.entries,
      DeckStyle::pack,
      store.deck,
      store.standing,
      store.storeOpen,
      store.selling,
      store.prices,
    )

/**
 * Aspect ratio of the picture as shown (width over height): the crop on screen, which under ZOOM is the tube's,
 * else [shapedAspect].
 */
internal val PlayerModel.State.shownAspect: Float
  get() = screenCrop?.aspect ?: shapedAspect

internal val PlayerModel.State.osdShown: Boolean
  get() = osd.visible || (osd.always && deck.transport != Transport.Empty)

/**
 * Shows when the tape holds several videos, so a tape whose others failed still says so.
 */
internal val PlayerModel.State.listTab: PlayerListTab?
  get() =
    if (sheetEntries(list.rows).size > 1 &&
      tape.playing.isNotEmpty() &&
      deck.transport.loaded
    ) {
      PlayerListTab(partNumber, videoCount)
    } else {
      null
    }

internal val PlayerModel.State.videoCount: Int
  get() = if (tape.playing.isNotEmpty()) tape.playing.size else tape.videos

private val PlayerModel.State.partNumber: Int
  get() = deck.part.coerceIn(0, (videoCount - 1).coerceAtLeast(0)) + 1

/**
 * Dead only for a tape of one, also before the tape is in: the remote itself is disabled until the deck is loaded.
 */
internal val PlayerModel.State.remoteIndex: RemoteIndex
  get() =
    RemoteIndex(
      number = deck.indexTarget?.plus(1) ?: partNumber,
      live = videoCount != 1,
    )

internal val PlayerModel.State.playingPart: PartId?
  get() = tape.playing.getOrNull(deck.part)

package com.pocketvcr.core.model.settings

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.deck.DeckSettings
import com.pocketvcr.core.model.export.OwnText
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.tape.shelf.ShelfOrder
import com.pocketvcr.core.model.tape.shelf.ShelfView
import kotlinx.serialization.Serializable

/**
 * Gives every property a default, so a stored value written before a property existed still reads.
 */
@Immutable
@Serializable
internal data class AppSettings(
  val autoPlay: Boolean = true,
  val autoRewind: Boolean = true,
  val tapeSpeed: TapeSpeed = TapeSpeed.SP,
  val wear: Float = VhsLook.DefaultWear,
  val tvGlass: Boolean = false,
  val shelfOrder: ShelfOrder = ShelfOrder.RecentlyPlayed,
  val shelfView: ShelfView = ShelfView.Sleeves,
  val recordedDatesRead: Boolean = false,
  val vibration: Boolean = true,
  val deckSounds: Boolean = true,
  val introSeen: Boolean = false,
  val osdAlwaysOn: Boolean = false,
  val dateStamp: Boolean = true,
  // Applies to whichever tape is in the deck, not to one tape.
  val zoom: Boolean = false,
  val deckStyle: DeckStyle = DeckStyle.Rental,
  // Null matches the deck.
  val soundSet: SoundSet? = null,
  val usageCounts: Boolean = true,
  // Nothing is written or sent until the notice has been shown.
  val usageCountsNoticeShown: Boolean = false,
  // A debug build counts nothing unless this is on.
  val usageCountsInDebugBuilds: Boolean = false,
  // A VHS copy starts with the deck's blue screen.
  val tapeLeader: Boolean = true,
  // The last own text a member set, offered again on the next copy.
  val ownText: OwnText? = null,
) {
  /**
   * Gives the chosen set, which stays after a refund until another is chosen. With none chosen, plays the
   * deck's own sounds where [owns] has their pack, and the Rental's otherwise.
   */
  fun sounds(owns: (Pack) -> Boolean): SoundSet =
    soundSet ?: deckStyle.sounds.takeIf { owns(it.pack) } ?: SoundSet.Rental

  val deck: DeckSettings
    get() = DeckSettings(autoPlay = autoPlay, autoRewind = autoRewind)

  /**
   * Starts tracking centred and keeps the picture's own shape on every new tape, whatever the settings.
   */
  fun defaultLook(seed: Int = VhsLook.DefaultSeed): VhsLook =
    VhsLook(wear = wear.coerceIn(0f, 1f), tapeSpeed = tapeSpeed, tvGlass = tvGlass, seed = seed)
}

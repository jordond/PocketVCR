package com.pocketvcr.core.model.settings

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.deck.DeckSettings
import com.pocketvcr.core.model.export.OwnText
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.shelf.ShelfOrder
import com.pocketvcr.core.model.tape.shelf.ShelfView
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/**
 * Gives every property a default, so a stored value written before a property existed still reads.
 */
@Immutable
@Serializable
@OptIn(ExperimentalSerializationApi::class)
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
  // A VHS copy starts with the deck's blue screen. Off until it is asked for. Always written, so a choice that
  // matches the default is still a choice if the default changes: it was on, and the change read every unwritten
  // one as off.
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val tapeLeader: Boolean = false,
  // The last own text a member set, offered again on the next copy.
  val ownText: OwnText? = null,
  // The case a member last saved a label in. A guest's saves never change it.
  val lastCase: TapeCase = TapeCase.Sleeve,
  // The season the holiday theme was turned off for. A later season shows it again.
  val holidayOffFor: Int? = null,
) {
  /**
   * Shows the holiday theme in [season] unless it was turned off for that season. Null [season] is out of season.
   */
  fun holidayShown(season: Int?): Boolean = season != null && holidayOffFor != season

  /**
   * Gives the case a new tape comes in: the last one a member saved, while [owns] has its pack, and a sleeve
   * otherwise.
   */
  fun newTapeCase(owns: (Pack) -> Boolean): TapeCase =
    lastCase.takeIf { case -> case.pack?.let(owns) ?: true } ?: TapeCase.Sleeve

  /**
   * Remembers [case] for the next new tape when [owns] has the members' case, and leaves the settings as they are
   * for a guest.
   */
  fun savedIn(
    case: TapeCase,
    owns: (Pack) -> Boolean,
  ): AppSettings = if (owns(Pack.MembersCase)) copy(lastCase = case) else this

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

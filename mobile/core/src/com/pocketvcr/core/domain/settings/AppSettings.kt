package com.pocketvcr.core.domain.settings

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.deck.DeckSettings
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.tape.ShelfOrder
import com.pocketvcr.core.domain.tape.ShelfView
import kotlinx.serialization.Serializable

/**
 * What the user has set for the whole app: the two deck switches, the three defaults a
 * new tape starts with and how the shelf is sorted, and whether the recorded dates of the tapes already on the shelf have been read. Every property has a default, so a stored value written before a
 * property existed still reads.
 */
@Immutable
@Serializable
data class AppSettings(
  val autoPlay: Boolean = true,
  val autoRewind: Boolean = true,
  val tapeSpeed: TapeSpeed = TapeSpeed.SP,
  /** From 0, a fresh tape, to 1, a worn one. */
  val wear: Float = VhsLook.DefaultWear,
  val tvGlass: Boolean = true,
  val shelfOrder: ShelfOrder = ShelfOrder.RecentlyPlayed,
  /** How the shelf lays its tapes out. */
  val shelfView: ShelfView = ShelfView.Sleeves,
  val recordedDatesRead: Boolean = false,
  val vibration: Boolean = true,
  val deckSounds: Boolean = true,
  val introSeen: Boolean = false,
  /** The DISPLAY key: the player's on-screen display stays up and does not hide after a few seconds. */
  val osdAlwaysOn: Boolean = false,
  /** A camera's date stamp key: the date a tape was made is written on its picture. */
  val dateStamp: Boolean = true,
  /** The television's ZOOM key: the picture fills the tube, on whichever tape is in the deck. */
  val zoom: Boolean = false,
  val deckStyle: DeckStyle = DeckStyle.Rental,
  /** The sounds that were chosen, or null to match the deck. */
  val soundSet: SoundSet? = null,
  /** The Usage counts switch. On until it is turned off. */
  val usageCounts: Boolean = true,
  /** Whether the notice of the usage counts has been shown. Until it has, nothing is written or sent. */
  val usageCountsNoticeShown: Boolean = false,
  /** The internal settings' switch: a debug build counts nothing unless this is on. */
  val usageCountsInDebugBuilds: Boolean = false,
) {
  /**
   * The sounds the deck makes now. A set that was chosen is the one, and stays the one after a
   * refund until another is chosen. Matching the deck plays the deck's own sounds where
   * [owns] has their pack, and the Rental's otherwise.
   */
  fun sounds(owns: (Pack) -> Boolean): SoundSet =
    soundSet ?: deckStyle.sounds.takeIf { owns(it.pack) } ?: SoundSet.Rental

  val deck: DeckSettings
    get() = DeckSettings(autoPlay = autoPlay, autoRewind = autoRewind)

  /**
   * The look of a new tape. Tracking starts centred and the picture keeps its own shape on every
   * new tape, whatever the settings.
   */
  fun defaultLook(seed: Int = VhsLook.DefaultSeed): VhsLook =
    VhsLook(wear = wear.coerceIn(0f, 1f), tapeSpeed = tapeSpeed, tvGlass = tvGlass, seed = seed)
}

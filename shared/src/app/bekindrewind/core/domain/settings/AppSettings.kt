package app.bekindrewind.core.domain.settings

import androidx.compose.runtime.Immutable
import app.bekindrewind.core.domain.deck.DeckSettings
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.ShelfOrder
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
  val recordedDatesRead: Boolean = false,
  val vibration: Boolean = true,
  val deckSounds: Boolean = true,
  val introSeen: Boolean = false,
  /** The DISPLAY key: the player's on-screen display stays up and does not hide after a few seconds. */
  val osdAlwaysOn: Boolean = false,
) {
  val deck: DeckSettings
    get() = DeckSettings(autoPlay = autoPlay, autoRewind = autoRewind)

  /**
   * The look of a new tape. Tracking starts centred and the picture keeps its own shape on every
   * new tape, whatever the settings.
   */
  fun defaultLook(seed: Int = VhsLook.DefaultSeed): VhsLook =
    VhsLook(wear = wear.coerceIn(0f, 1f), tapeSpeed = tapeSpeed, tvGlass = tvGlass, seed = seed)
}

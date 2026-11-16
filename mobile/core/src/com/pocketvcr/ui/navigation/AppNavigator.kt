package com.pocketvcr.ui.navigation

import androidx.compose.runtime.Stable
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.feature.deck.navigation.PlayerRoute
import com.pocketvcr.feature.export.navigation.ExportRoute
import com.pocketvcr.feature.gallery.navigation.KitGalleryRoute
import com.pocketvcr.feature.intro.navigation.IntroRoute
import com.pocketvcr.feature.library.navigation.LabelMakerRoute
import com.pocketvcr.feature.library.navigation.ShelfRoute
import com.pocketvcr.feature.library.navigation.VideoGridRoute
import com.pocketvcr.feature.membership.navigation.CardRoute
import com.pocketvcr.feature.membership.navigation.CategoryRoute
import com.pocketvcr.feature.membership.navigation.JoinedRoute
import com.pocketvcr.feature.membership.navigation.OwnStoreRoute
import com.pocketvcr.feature.membership.navigation.PackRoute
import com.pocketvcr.feature.membership.navigation.StoreRoute
import com.pocketvcr.feature.settings.navigation.AppIconRoute
import com.pocketvcr.feature.settings.navigation.DeckRoute
import com.pocketvcr.feature.settings.navigation.LicencesRoute
import com.pocketvcr.feature.settings.navigation.SettingsRoute
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.navigation.PlayerEntry

@Stable
interface AppNavigator {
  fun back()

  /** [origin] is the tape's sleeve as the shelf showed it, for the takeover to pull the tape out of. */
  fun toPlayer(
    tape: TapeId,
    entry: PlayerEntry,
    origin: SleeveOrigin? = null,
  )

  /** The origin given to [toPlayer], handed over once. It is lost with the process, so a restored player has none. */
  fun takePlayerOrigin(): SleeveOrigin?

  /** The taping of a new tape, which is drawn above every screen. */
  val taping: TapingSession

  /** Leaves the video grid for the shelf, where the new [tape] is put before it plays. */
  fun shelveNewTape(tape: TapeId)

  fun toVideoGrid()

  fun toLabelMaker(tape: TapeId)

  fun toExport(tape: TapeId)

  fun toKitGallery()

  fun toSettings()

  fun toIntro()

  /** Leaves the intro for the shelf when it is the first screen, and for the screen it was opened from otherwise. */
  fun leaveIntro()

  fun toLicences()

  fun toAppIcon()

  /** The deck chooser, in Settings under Look. */
  fun toDeck()

  fun toStore()

  fun toCard()

  fun toCategory(kind: PackKind)

  fun toPack(pack: Pack)

  fun toOwnStore()

  /** The takeover that follows a purchase of [item], over the screen it was bought on. */
  fun toJoined(item: StoreItem)
}

internal class DefaultAppNavigator(
  private val backStack: NavBackStack<NavKey>,
  navigations: Collection<FeatureNavigation> = emptyList(),
) : AppNavigator {
  val entries: (NavKey) -> NavEntry<NavKey> =
    entryProvider {
      navigations.forEach { navigation ->
        with(navigation) { registerEntries(this@DefaultAppNavigator) }
      }
    }

  private var playerOrigin: SleeveOrigin? = null

  /** The window has room for Settings and Licences side by side. */
  private var twoPane = false

  /**
   * The host says whether the window has two panes. With two, Settings is never alone: its end
   * pane shows Licences, which is added to a Settings that is already on top.
   */
  fun windowChanged(twoPane: Boolean) {
    this.twoPane = twoPane
    if (twoPane && backStack.lastOrNull() == SettingsRoute) backStack.add(LicencesRoute)
  }

  override val taping = TapingSession()

  /**
   * Never pops the root: the display throws on an empty back stack. While a tape is being made
   * nothing goes back, and once it has been made going back skips to it on the shelf. Settings and
   * Licences side by side are one screen, so one step back leaves both.
   */
  override fun back() {
    if (taping.showing) {
      taping.skip()
      return
    }
    if (backStack.size <= 1) return
    val both = besideSettings() && backStack.size > 2
    backStack.removeAt(backStack.lastIndex)
    if (both) backStack.removeAt(backStack.lastIndex)
  }

  /** Only one tape is in the deck at a time, so a player is never opened over a player. From the video grid it takes the grid's place, so that eject returns to the shelf. */
  override fun toPlayer(
    tape: TapeId,
    entry: PlayerEntry,
    origin: SleeveOrigin?,
  ) {
    if (backStack.lastOrNull() is PlayerRoute) return
    playerOrigin = origin
    if (backStack.lastOrNull() == VideoGridRoute) backStack.removeAt(backStack.lastIndex)
    backStack.add(PlayerRoute(tape, entry))
  }

  override fun takePlayerOrigin(): SleeveOrigin? = playerOrigin.also { playerOrigin = null }

  override fun shelveNewTape(tape: TapeId) {
    if (backStack.lastOrNull() == VideoGridRoute) backStack.removeAt(backStack.lastIndex)
    taping.taped(tape)
  }

  override fun toVideoGrid() = push(VideoGridRoute)

  override fun toLabelMaker(tape: TapeId) = push(LabelMakerRoute(tape))

  override fun toExport(tape: TapeId) = push(ExportRoute(tape))

  override fun toKitGallery() = push(KitGalleryRoute)

  override fun toSettings() {
    if (backStack.lastOrNull() == SettingsRoute || besideSettings()) return
    backStack.add(SettingsRoute)
    if (twoPane) backStack.add(LicencesRoute)
  }

  /** Licences is on top with Settings under it, which with two panes are side by side. */
  private fun besideSettings(): Boolean =
    twoPane && backStack.lastOrNull() == LicencesRoute && backStack.getOrNull(backStack.lastIndex - 1) == SettingsRoute

  override fun toIntro() = push(IntroRoute)

  override fun leaveIntro() {
    if (backStack.lastOrNull() != IntroRoute) return
    if (backStack.size > 1) {
      backStack.removeAt(backStack.lastIndex)
    } else {
      backStack[0] = ShelfRoute
    }
  }

  override fun toLicences() = push(LicencesRoute)

  override fun toAppIcon() = push(AppIconRoute)

  override fun toDeck() = push(DeckRoute)

  override fun toStore() = push(StoreRoute)

  override fun toCard() = push(CardRoute)

  override fun toCategory(kind: PackKind) = push(CategoryRoute(kind))

  override fun toPack(pack: Pack) = push(PackRoute(pack))

  override fun toOwnStore() = push(OwnStoreRoute)

  override fun toJoined(item: StoreItem) = push(JoinedRoute(item))

  private fun push(route: NavKey) {
    if (backStack.lastOrNull() != route) backStack.add(route)
  }
}

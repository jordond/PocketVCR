package com.pocketvcr.ui.navigation

import androidx.compose.runtime.Stable
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import com.pocketvcr.core.domain.config.StoreTarget
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.feature.deck.navigation.PlayerRoute
import com.pocketvcr.feature.export.navigation.ExportRoute
import com.pocketvcr.feature.gallery.navigation.KitGalleryRoute
import com.pocketvcr.feature.intro.navigation.IntroRoute
import com.pocketvcr.feature.library.navigation.LabelMakerRoute
import com.pocketvcr.feature.library.navigation.ShelfRoute
import com.pocketvcr.feature.library.navigation.TapeContentsRoute
import com.pocketvcr.feature.library.navigation.VideoGridRoute
import com.pocketvcr.feature.membership.navigation.CardRoute
import com.pocketvcr.feature.membership.navigation.CategoryRoute
import com.pocketvcr.feature.membership.navigation.JoinedRoute
import com.pocketvcr.feature.membership.navigation.OwnStoreRoute
import com.pocketvcr.feature.membership.navigation.PackRoute
import com.pocketvcr.feature.membership.navigation.StoreRoute
import com.pocketvcr.feature.settings.navigation.AppIconRoute
import com.pocketvcr.feature.settings.navigation.DeckRoute
import com.pocketvcr.feature.settings.navigation.InternalSettingsRoute
import com.pocketvcr.feature.settings.navigation.LicencesRoute
import com.pocketvcr.feature.settings.navigation.SettingsRoute
import com.pocketvcr.feature.trim.navigation.TrimRoute
import com.pocketvcr.ui.components.SleeveOrigin
import kotlin.time.Duration

@Stable
interface AppNavigator {
  fun back()

  /** [origin] is the tape's sleeve as the shelf showed it, for the takeover to pull the tape out of. */
  fun toPlayer(
    tape: TapeId,
    entry: PlayerEntry = PlayerEntry.FromShelf,
    origin: SleeveOrigin? = null,
  )

  /** The origin given to [toPlayer], handed over once. It is lost with the process, so a restored player has none. */
  fun takePlayerOrigin(): SleeveOrigin?

  /** The taping of a new tape, which is drawn above every screen. */
  val taping: TapingSession

  /** Leaves the video grid for the shelf, where the new [tape] is put and stays. */
  fun shelveNewTape(tape: TapeId)

  /**
   * [browsed] are videos the system picker already brought, where the library cannot be listed: the
   * grid tapes them onto one tape as it does its own.
   */
  fun toVideoGrid(
    addTo: TapeId? = null,
    browsed: List<VideoRef> = emptyList(),
  )

  /** The videos given to [toVideoGrid], handed over once, so a grid that is made again does not tape them twice. */
  fun takeBrowsed(): List<VideoRef>

  fun toTapeContents(tape: TapeId)

  /** [at] is where in the video the picture opens, null for the start. [from] is where back leads. */
  fun toTrim(
    tape: TapeId,
    part: PartId,
    at: Duration? = null,
    from: TrimOrigin = TrimOrigin.Shelf,
  )

  /** Leaves the trim screen for where it was opened from. Only the trim screen on top is left, so a second leave pops nothing more. */
  fun leaveTrim()

  /**
   * Leaves the trim screen that was opened from the player, and puts [tape] in the deck again.
   * [part] is the video that was being trimmed, and the player opens wound to it.
   */
  fun returnToPlayer(
    tape: TapeId,
    part: PartId,
  )

  /** Leaves the video grid for the screen it was opened from, and the taping that is up plays its closing motion over it. */
  fun leaveGrid()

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

  /** The internal settings of a development build, behind the version row in Settings. */
  fun toInternalSettings()

  fun toStore()

  fun toCard()

  fun toCategory(kind: PackKind)

  fun toPack(pack: Pack)

  fun toOwnStore()

  /** The takeover that follows a purchase of [item], over the screen it was bought on. */
  fun toJoined(item: StoreItem)
}

/** Opens what a promo or an entry point names. A bundle is sold on its kind's page. */
fun AppNavigator.toStoreTarget(target: StoreTarget) {
  when (target) {
    StoreTarget.Store -> toStore()
    StoreTarget.Card -> toCard()
    StoreTarget.OwnTheStore -> toOwnStore()
    is StoreTarget.Category -> toCategory(target.kind)
    is StoreTarget.Bundle -> toCategory(target.kind)
    is StoreTarget.OfPack -> toPack(target.pack)
  }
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
  private var browsed = emptyList<VideoRef>()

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
    if (backStack.lastOrNull() is VideoGridRoute) backStack.removeAt(backStack.lastIndex)
    backStack.add(PlayerRoute(tape, entry))
  }

  override fun takePlayerOrigin(): SleeveOrigin? = playerOrigin.also { playerOrigin = null }

  override fun shelveNewTape(tape: TapeId) {
    if (backStack.lastOrNull() is VideoGridRoute) backStack.removeAt(backStack.lastIndex)
    taping.taped(tape)
  }

  override fun toVideoGrid(
    addTo: TapeId?,
    browsed: List<VideoRef>,
  ) {
    this.browsed = browsed
    push(VideoGridRoute(addTo))
  }

  override fun takeBrowsed(): List<VideoRef> = browsed.also { browsed = emptyList() }

  override fun toTapeContents(tape: TapeId) = push(TapeContentsRoute(tape))

  override fun toTrim(
    tape: TapeId,
    part: PartId,
    at: Duration?,
    from: TrimOrigin,
  ) {
    // The player that sent it is out of the deck for good, so the trim screen takes its place.
    if (from == TrimOrigin.Player && backStack.lastOrNull() is PlayerRoute) backStack.removeAt(backStack.lastIndex)
    push(TrimRoute(tape, part, at, from))
  }

  override fun leaveTrim() {
    if (backStack.lastOrNull() is TrimRoute) back()
  }

  override fun returnToPlayer(
    tape: TapeId,
    part: PartId,
  ) {
    if (backStack.size > 1 && backStack.lastOrNull() is TrimRoute) backStack.removeAt(backStack.lastIndex)
    toPlayer(tape, PlayerEntry.AtPart(part))
  }

  override fun leaveGrid() {
    if (backStack.size > 1 && backStack.lastOrNull() is VideoGridRoute) backStack.removeAt(backStack.lastIndex)
    if (taping.showing) taping.rewind() else taping.clear()
  }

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

  override fun toIntro() = push(IntroRoute())

  override fun leaveIntro() {
    if (backStack.lastOrNull() !is IntroRoute) return
    if (backStack.size > 1) {
      backStack.removeAt(backStack.lastIndex)
    } else {
      backStack[0] = ShelfRoute
    }
  }

  override fun toLicences() = push(LicencesRoute)

  override fun toAppIcon() = push(AppIconRoute)

  override fun toDeck() = push(DeckRoute)

  override fun toInternalSettings() = push(InternalSettingsRoute)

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

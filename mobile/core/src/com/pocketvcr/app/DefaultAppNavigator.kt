package com.pocketvcr.app

import androidx.compose.runtime.snapshotFlow
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.navigation.AppIconRoute
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.navigation.CardRoute
import com.pocketvcr.navigation.CategoryRoute
import com.pocketvcr.navigation.DeckStyleRoute
import com.pocketvcr.navigation.ExportRoute
import com.pocketvcr.navigation.FeatureNavigation
import com.pocketvcr.navigation.InternalSettingsRoute
import com.pocketvcr.navigation.IntroRoute
import com.pocketvcr.navigation.JoinedRoute
import com.pocketvcr.navigation.LabelMakerRoute
import com.pocketvcr.navigation.LicencesRoute
import com.pocketvcr.navigation.OwnStoreRoute
import com.pocketvcr.navigation.PackRoute
import com.pocketvcr.navigation.PlayerEntry
import com.pocketvcr.navigation.PlayerRoute
import com.pocketvcr.navigation.Route
import com.pocketvcr.navigation.SettingsRoute
import com.pocketvcr.navigation.ShelfRoute
import com.pocketvcr.navigation.StoreRoute
import com.pocketvcr.navigation.TapeContentsRoute
import com.pocketvcr.navigation.TrimOrigin
import com.pocketvcr.navigation.TrimRoute
import com.pocketvcr.navigation.VideoGridRoute
import com.pocketvcr.ui.takeover.PlayerOrigin
import com.pocketvcr.ui.taping.TapingSession
import kotlin.time.Duration

internal class DefaultAppNavigator(
  private val backStack: NavBackStack<NavKey>,
  navigations: Collection<FeatureNavigation> = emptyList(),
  val taping: TapingSession = TapingSession(),
  val playerOrigin: PlayerOrigin = PlayerOrigin(),
) : AppNavigator {
  val entries: (NavKey) -> NavEntry<NavKey> =
    entryProvider {
      navigations.forEach { navigation ->
        with(navigation) { registerEntries(this@DefaultAppNavigator) }
      }
    }

  override val playerCovered: Boolean
    get() = backStack.lastOrNull() !is PlayerRoute

  private var browsed = emptyList<VideoRef>()

  /**
   * Counts a [AnalyticsEvent.ScreenView] for the screen on top now and each time it becomes another, by its
   * kind alone, until the caller is cancelled. A route that is not counted leaves the last one standing, and
   * coming back from it to the same screen counts that screen again. Changes are seen as each snapshot is
   * applied: two applied in separate dispatches within one frame both count, and a stack ending in Settings
   * restored into a two-pane window counts only Licences, as side by side they are one screen.
   */
  suspend fun countScreenViews(analytics: Analytics) {
    snapshotFlow { screenOf(backStack.lastOrNull() as? Route) }
      .collect { screen -> screen?.let { analytics.track(AnalyticsEvent.ScreenView(it)) } }
  }

  private var twoPane = false

  /**
   * Keeps Settings never alone in two panes: its end pane shows Licences, which is added to a Settings that
   * is already on top.
   */
  fun windowChanged(twoPane: Boolean) {
    this.twoPane = twoPane
    if (twoPane && backStack.lastOrNull() == SettingsRoute) backStack.add(LicencesRoute)
  }

  /**
   * Never pops the root: the display throws on an empty back stack. While a tape is being made nothing goes
   * back, and once it has been made going back skips to it on the shelf. Settings and Licences side by side
   * are one screen, so one step back leaves both.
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

  /**
   * Never opens a player over a player, as only one tape is in the deck at a time. From the video grid the
   * player takes the grid's place, so that eject returns to the shelf.
   */
  override fun toPlayer(
    tape: TapeId,
    entry: PlayerEntry,
  ) {
    if (backStack.lastOrNull() is PlayerRoute) {
      playerOrigin.refused()
      return
    }
    playerOrigin.opened(tape)
    if (backStack.lastOrNull() is VideoGridRoute) backStack.removeAt(backStack.lastIndex)
    backStack.add(PlayerRoute(tape, entry))
  }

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

  override fun toSettings() {
    if (backStack.lastOrNull() == SettingsRoute || besideSettings()) return
    backStack.add(SettingsRoute)
    if (twoPane) backStack.add(LicencesRoute)
  }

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

  override fun toDeckStyle() = push(DeckStyleRoute)

  override fun toInternalSettings() = push(InternalSettingsRoute)

  override fun toStore() = push(StoreRoute)

  override fun toCard() = push(CardRoute)

  override fun toCategory(kind: PackKind) = push(CategoryRoute(kind))

  override fun toPack(pack: Pack) = push(PackRoute(pack))

  override fun toOwnStore() = push(OwnStoreRoute)

  override fun toJoined(item: StoreItem) = push(JoinedRoute(item))

  private fun push(route: Route) {
    if (backStack.lastOrNull() != route) backStack.add(route)
  }
}

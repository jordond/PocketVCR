package com.pocketvcr.ui.navigation

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategyScope
import com.pocketvcr.feature.library.navigation.ShelfRoute
import com.pocketvcr.feature.settings.navigation.AppIconRoute
import com.pocketvcr.feature.settings.navigation.LicencesRoute
import com.pocketvcr.feature.settings.navigation.SettingsRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val Shelf = NavEntry<NavKey>(ShelfRoute) {}
private val Settings = NavEntry<NavKey>(SettingsRoute, metadata = SplitPaneMetadata.master()) {}
private val Licences = NavEntry<NavKey>(LicencesRoute, metadata = SplitPaneMetadata.detail(LicencesRoute)) {}
private val AppIcon = NavEntry<NavKey>(AppIconRoute) {}

class SplitPaneStrategyTest {
  private fun scene(
    enabled: Boolean,
    vararg entries: NavEntry<NavKey>,
  ): Scene<NavKey>? = with(SplitPaneStrategy(enabled)) { SceneStrategyScope<NavKey>().calculateScene(entries.toList()) }

  @Test
  fun masterThenDetail_withTwoPanes_areOneScene() {
    val scene = scene(enabled = true, Shelf, Settings, Licences)

    assertEquals(listOf(Settings, Licences), scene?.entries)
    assertEquals(LicencesRoute, (scene as? SplitPaneScene)?.route)
  }

  @Test
  fun masterThenDetail_withOnePane_areLeftToTheDisplay() {
    assertNull(scene(enabled = false, Shelf, Settings, Licences))
  }

  @Test
  fun masterAlone_isLeftToTheDisplay() {
    assertNull(scene(enabled = true, Shelf, Settings))
  }

  @Test
  fun entryThatIsNoDetail_overTheMaster_isLeftToTheDisplay() {
    assertNull(scene(enabled = true, Shelf, Settings, AppIcon))
  }

  @Test
  fun detailOverSomethingElse_isLeftToTheDisplay() {
    assertNull(scene(enabled = true, Shelf, Licences))
  }

  @Test
  fun scene_goesBackToWhatWasUnderBothPanes() {
    assertEquals(listOf(Shelf), scene(enabled = true, Shelf, Settings, Licences)?.previousEntries)
  }

  @Test
  fun scene_isKnownByItsMaster() {
    assertEquals(Settings.contentKey, scene(enabled = true, Shelf, Settings, Licences)?.key)
  }
}

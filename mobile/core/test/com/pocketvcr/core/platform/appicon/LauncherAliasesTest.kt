package com.pocketvcr.core.platform.appicon

import com.pocketvcr.core.domain.appicon.AppIcon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LauncherAliasesTest {
  @Test
  fun switchTo_anotherIcon_enablesItBeforeDisablingAnyOther() {
    val aliases = FakeLauncherAliases()

    aliases.switchTo(AppIcon.Stripes, previous = AppIcon.Rental)

    assertEquals(AppIcon.Stripes to true, aliases.calls.first())
    assertEquals(AppIcon.entries.filter { it != AppIcon.Stripes }.map { it to false }, aliases.calls.drop(1))
    assertEquals(setOf(AppIcon.Stripes), aliases.enabled)
    assertEquals(AppIcon.Stripes, aliases.showing())
  }

  @Test
  fun switchTo_aDisableThrows_restoresThePreviousAliasAsTheOnlyOne() {
    val aliases = FakeLauncherAliases(enabled = setOf(AppIcon.BlankTape), failOnce = AppIcon.BlankTape to false)

    assertFailsWith<IllegalStateException> { aliases.switchTo(AppIcon.LateNight, previous = AppIcon.BlankTape) }

    assertEquals(setOf(AppIcon.BlankTape), aliases.enabled)
    val restore = aliases.calls.dropWhile { it != (AppIcon.BlankTape to false) }.drop(1)
    assertEquals(AppIcon.BlankTape to true, restore.first())
  }

  @Test
  fun switchTo_theEnableThrows_leavesThePreviousAliasAlone() {
    val aliases = FakeLauncherAliases(enabled = setOf(AppIcon.Stripes), failOnce = AppIcon.LateNight to true)

    assertFailsWith<IllegalStateException> { aliases.switchTo(AppIcon.LateNight, previous = AppIcon.Stripes) }

    assertEquals(setOf(AppIcon.Stripes), aliases.enabled)
  }

  @Test
  fun showing_theManifestDefault_isTheDefaultIcon() {
    assertEquals(AppIcon.Default, FakeLauncherAliases().showing())
  }
}

/** [enabled] holds only what was set at run time, as `getComponentEnabledSetting` does. */
private class FakeLauncherAliases(
  enabled: Set<AppIcon> = emptySet(),
  private var failOnce: Pair<AppIcon, Boolean>? = null,
) : LauncherAliases {
  val enabled = enabled.toMutableSet()
  val calls = mutableListOf<Pair<AppIcon, Boolean>>()

  override fun isEnabled(icon: AppIcon): Boolean = icon in enabled

  override fun setEnabled(
    icon: AppIcon,
    enabled: Boolean,
  ) {
    calls += icon to enabled
    if (failOnce == icon to enabled) {
      failOnce = null
      error("the launcher said no")
    }
    if (enabled) this.enabled += icon else this.enabled -= icon
  }
}

package com.pocketvcr.core.platform.appicon

import com.pocketvcr.core.domain.appicon.AppIcon

/** Holds the icon the system would, and records every switch it was asked for. */
class FakeAppIconSwitcher(
  var showing: AppIcon = AppIcon.Default,
  override val isSupported: Boolean = true,
  override val mayDropHomeShortcut: Boolean = false,
  var closesApp: Boolean = false,
  var fails: Boolean = false,
) : AppIconSwitcher {
  val switches = mutableListOf<AppIcon>()

  override suspend fun current(): AppIcon = showing

  override suspend fun closesApp(icon: AppIcon): Boolean = closesApp

  override suspend fun set(icon: AppIcon): Boolean {
    switches += icon
    if (fails) return false
    showing = icon
    return true
  }
}

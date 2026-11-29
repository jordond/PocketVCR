package com.pocketvcr.core.platform.appicon

import co.touchlab.kermit.Logger
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.appicon.AppIcon

private val Log = Logger.withTag("LauncherAliases")

/**
 * Android's launcher activity-aliases, in common code so the order of a switch is tested on every platform's run.
 */
internal interface LauncherAliases {
  /**
   * True only for an alias enabled at run time. The manifest's default reads false.
   */
  fun isEnabled(icon: AppIcon): Boolean

  fun setEnabled(
    icon: AppIcon,
    enabled: Boolean,
  )
}

/**
 * The manifest enables only the default alias.
 */
internal fun LauncherAliases.showing(): AppIcon =
  AppIcon.entries.firstOrNull { it != AppIcon.Default && isEnabled(it) } ?: AppIcon.Default

/**
 * Enables [icon] before disabling the rest, so the app has two launcher entries in between and never none.
 * A throw part way puts [previous] back as the only alias, as far as it can, and is thrown again.
 */
internal fun LauncherAliases.switchTo(
  icon: AppIcon,
  previous: AppIcon,
) {
  var shown = false
  try {
    showOnly(icon)
    shown = true
  } finally {
    if (!shown) restore(previous)
  }
}

private fun LauncherAliases.showOnly(icon: AppIcon) {
  setEnabled(icon, true)
  AppIcon.entries.filter { it != icon }.forEach { setEnabled(it, false) }
}

private fun LauncherAliases.restore(previous: AppIcon) {
  (listOf(previous) + AppIcon.entries.filter { it != previous }).forEach { alias ->
    nullOnFailure(Log, "Restoring launcher alias ${alias.androidAlias} failed") { setEnabled(alias, alias == previous) }
  }
}

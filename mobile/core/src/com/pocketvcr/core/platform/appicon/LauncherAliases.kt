package com.pocketvcr.core.platform.appicon

import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.appicon.AppIcon

private val Log = Logger.withTag("LauncherAliases")

/**
 * Android's launcher activity-aliases, one for each [AppIcon]. It is in common code so that the
 * order of a switch is tested on every platform's test run.
 */
internal interface LauncherAliases {
  /** True only for an alias that was enabled at run time. The manifest's default reads false. */
  fun isEnabled(icon: AppIcon): Boolean

  fun setEnabled(
    icon: AppIcon,
    enabled: Boolean,
  )
}

/** The manifest enables only the default alias, so with no other alias switched on the default is showing. */
internal fun LauncherAliases.showing(): AppIcon =
  AppIcon.entries.firstOrNull { it != AppIcon.Default && isEnabled(it) } ?: AppIcon.Default

/**
 * Enables [icon] before it disables the rest, so that in between the app has two launcher entries
 * and never none. A throw part way puts [previous] back as the only alias, as far as it can, and
 * is thrown again.
 */
internal fun LauncherAliases.switchTo(
  icon: AppIcon,
  previous: AppIcon,
) {
  try {
    showOnly(icon)
  } catch (cause: Exception) {
    restore(previous)
    throw cause
  }
}

private fun LauncherAliases.showOnly(icon: AppIcon) {
  setEnabled(icon, true)
  AppIcon.entries.filter { it != icon }.forEach { setEnabled(it, false) }
}

private fun LauncherAliases.restore(previous: AppIcon) {
  (listOf(previous) + AppIcon.entries.filter { it != previous }).forEach { alias ->
    runCatching { setEnabled(alias, alias == previous) }
      .onFailure { Log.w(it) { "Restoring launcher alias ${alias.androidAlias} failed" } }
  }
}

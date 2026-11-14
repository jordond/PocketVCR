package com.pocketvcr.core.platform.appicon

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.appicon.AppIcon
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Log = Logger.withTag("AppIconSwitcher")

internal actual fun platformAppIconSwitcher(): AppIconSwitcher = AndroidAppIconSwitcher()

internal class AndroidAppIconSwitcher(
  private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AppIconSwitcher {
  override val isSupported: Boolean = true

  override val mayDropHomeShortcut: Boolean = true

  override suspend fun current(): AppIcon = withContext(dispatcher) { aliases().showing() }

  /**
   * Read off the task's base intent and not the Activity's: `onNewIntent` replaces the latter, which
   * would hide that the task was opened through a launcher alias.
   */
  override suspend fun closesApp(icon: AppIcon): Boolean =
    withContext(dispatcher) {
      val aliases = aliases()
      val disabled = AppIcon.entries.filter { it != icon }.mapTo(mutableSetOf(), aliases::component)
      FileKit.context
        .getSystemService(ActivityManager::class.java)
        .appTasks
        .any { it.taskInfo?.baseIntent?.component in disabled }
    }

  override suspend fun set(icon: AppIcon): Boolean =
    withContext(dispatcher) {
      try {
        val aliases = aliases()
        aliases.switchTo(icon, previous = aliases.showing())
        true
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (cause: Exception) {
        Log.e(cause) { "Switching the launcher alias to ${icon.id} failed" }
        false
      }
    }

  private fun aliases(): PackageManagerAliases = PackageManagerAliases(FileKit.context)
}

/**
 * The alias classes are looked up in the installed manifest and never derived from the application
 * class: Play's integrity protection replaces that with `com.pairip.application.Application`, so a
 * derived name is a component that does not exist, and only in the build Play delivers.
 */
private class PackageManagerAliases(
  context: Context,
) : LauncherAliases {
  private val packageManager = context.packageManager
  private val packageName = context.packageName
  private val aliasClasses: List<String> by lazy {
    val flags = PackageManager.GET_ACTIVITIES or PackageManager.MATCH_DISABLED_COMPONENTS
    val info =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
      } else {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageName, flags)
      }
    info.activities
      .orEmpty()
      .filter { it.targetActivity != null }
      .map { it.name }
  }

  override fun isEnabled(icon: AppIcon): Boolean =
    packageManager.getComponentEnabledSetting(component(icon)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

  override fun setEnabled(
    icon: AppIcon,
    enabled: Boolean,
  ) {
    val state =
      if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    packageManager.setComponentEnabledSetting(component(icon), state, PackageManager.DONT_KILL_APP)
  }

  fun component(icon: AppIcon): ComponentName {
    val aliasClass =
      aliasClasses.singleOrNull { it.substringAfterLast('.') == icon.androidAlias }
        ?: error("No launcher alias ${icon.androidAlias} in $packageName")
    return ComponentName(packageName, aliasClass)
  }
}

package com.pocketvcr.core.platform.appicon

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.ktx.valueOnFailure
import com.pocketvcr.core.model.appicon.AppIcon
import com.pocketvcr.core.platform.app.AppContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

private val Log = Logger.withTag("AppIconSwitcher")

internal actual fun platformAppIconSwitcher(
  io: CoroutineDispatcher,
  main: CoroutineDispatcher,
): AppIconSwitcher = AndroidAppIconSwitcher(io)

internal class AndroidAppIconSwitcher(
  private val dispatcher: CoroutineDispatcher,
) : AppIconSwitcher {
  override val isSupported: Boolean = true

  override val mayDropHomeShortcut: Boolean = true

  override suspend fun current(): AppIcon = withContext(dispatcher) { aliases().showing() }

  /**
   * Reads the task's base intent: `onNewIntent` replaces the Activity's, hiding that a launcher alias opened it.
   */
  override suspend fun closesApp(icon: AppIcon): Boolean =
    withContext(dispatcher) {
      val aliases = aliases()
      val disabled = AppIcon.entries.filter { it != icon }.mapTo(mutableSetOf(), aliases::component)
      AppContext.context
        .getSystemService(ActivityManager::class.java)
        .appTasks
        .any { it.taskInfo?.baseIntent?.component in disabled }
    }

  override suspend fun set(icon: AppIcon): Boolean =
    withContext(dispatcher) {
      valueOnFailure(Log, "Switching the launcher alias to ${icon.id} failed", Severity.Error, onFailure = { false }) {
        val aliases = aliases()
        aliases.switchTo(icon, previous = aliases.showing())
        true
      }
    }

  private fun aliases(): PackageManagerAliases = PackageManagerAliases(AppContext.context)
}

/**
 * Looks the alias classes up in the installed manifest, never from the application class: Play's
 * integrity protection replaces that with `com.pairip.application.Application`, only in the build Play
 * delivers, so a derived name is a component that does not exist.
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

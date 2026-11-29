package com.pocketvcr.core.platform.appicon

import co.touchlab.kermit.Logger
import com.pocketvcr.core.model.appicon.AppIcon
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSError
import platform.UIKit.UIApplication
import platform.UIKit.alternateIconName
import platform.UIKit.setAlternateIconName
import platform.UIKit.supportsAlternateIcons
import kotlin.coroutines.resume

private val Log = Logger.withTag("AppIconSwitcher")

internal actual fun platformAppIconSwitcher(
  io: CoroutineDispatcher,
  main: CoroutineDispatcher,
): AppIconSwitcher = IosAppIconSwitcher(main)

internal class IosAppIconSwitcher(
  private val main: CoroutineDispatcher,
) : AppIconSwitcher {
  override val isSupported: Boolean
    get() = UIApplication.sharedApplication.supportsAlternateIcons

  override val mayDropHomeShortcut: Boolean = false

  override suspend fun current(): AppIcon =
    withContext(main) {
      val name = UIApplication.sharedApplication.alternateIconName
      AppIcon.entries.firstOrNull { name != null && it.iosName == name } ?: AppIcon.Default
    }

  override suspend fun closesApp(icon: AppIcon): Boolean = false

  override suspend fun set(icon: AppIcon): Boolean =
    withContext(main) {
      suspendCancellableCoroutine { continuation ->
        UIApplication.sharedApplication.setAlternateIconName(icon.iosName) { error: NSError? ->
          if (error != null) Log.e { "Switching the app icon to ${icon.id} failed: ${error.localizedDescription}" }
          continuation.resume(error == null)
        }
      }
    }
}

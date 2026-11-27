package com.pocketvcr.core.platform.analytics

import com.pocketvcr.core.domain.config.ConfigServer
import io.ktor.client.engine.darwin.Darwin
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.UIKit.UIDevice
import platform.UIKit.UIUserInterfaceIdiomPad
import platform.posix.uname
import platform.posix.utsname

internal actual fun platformAnalyticsParts(server: ConfigServer): AnalyticsParts? {
  // In Caches: not backed up, and the system may empty it, which only loses counts.
  val caches = NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).firstOrNull() as? String
  val device = UIDevice.currentDevice
  return caches?.let {
    AnalyticsParts(
      segments = FileSegments(FileSystem.SYSTEM, it.toPath() / UsageQueueDirectory),
      sender = HttpEventSender(server) { Darwin.create() },
      facts =
        DeviceFacts(
          os = device.systemVersion,
          model = machine(),
          form = if (device.userInterfaceIdiom == UIUserInterfaceIdiomPad) FormFactor.Tablet else FormFactor.Phone,
        ),
    )
  }
}

/** The hardware's name, such as `iPhone17,2`. A simulator names the device it stands in for. */
@OptIn(ExperimentalForeignApi::class)
private fun machine(): String =
  (NSProcessInfo.processInfo.environment["SIMULATOR_MODEL_IDENTIFIER"] as? String)
    ?: memScoped {
      val name = alloc<utsname>()
      if (uname(name.ptr) == 0) name.machine.toKString() else ""
    }

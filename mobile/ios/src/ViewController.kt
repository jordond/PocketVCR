package com.pocketvcr

import androidx.compose.ui.window.ComposeUIViewController
import com.pocketvcr.app.App
import com.pocketvcr.core.platform.launch.processLaunchSwitches
import platform.UIKit.UIViewController

/**
 * Swift calls this as ViewControllerKt.ViewController(), the name from the toolchain template.
 */
@Suppress("ktlint:standard:function-naming")
fun ViewController(): UIViewController {
  val switches = processLaunchSwitches()
  return ComposeUIViewController { App(switches) }
}

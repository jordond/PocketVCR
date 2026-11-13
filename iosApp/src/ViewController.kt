package com.pocketvcr

import androidx.compose.ui.window.ComposeUIViewController
import com.pocketvcr.core.platform.launch.processLaunchSwitches
import platform.UIKit.UIViewController

// Called from Swift as ViewControllerKt.ViewController(); the name is the toolchain template's.
@Suppress("ktlint:standard:function-naming")
fun ViewController(): UIViewController {
  val switches = processLaunchSwitches()
  return ComposeUIViewController { App(switches) }
}

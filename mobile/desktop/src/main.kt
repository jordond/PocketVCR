package com.pocketvcr

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.pocketvcr.app.App
import io.github.vinceglb.filekit.FileKit

private const val AppId = "com.pocketvcr"

fun main() {
  FileKit.init(AppId)
  application {
    Window(onCloseRequest = ::exitApplication, title = "PocketVCR") {
      App()
    }
  }
}

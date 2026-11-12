package app.bekindrewind

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import io.github.vinceglb.filekit.FileKit

private const val AppId = "app.bekindrewind"

fun main() {
  FileKit.init(AppId)
  application {
    Window(onCloseRequest = ::exitApplication, title = "bekindrewind") {
      App()
    }
  }
}

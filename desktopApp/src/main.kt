package app.bekindrewind

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() =
  application {
    Window(onCloseRequest = ::exitApplication, title = "bekindrewind") {
      App()
    }
  }

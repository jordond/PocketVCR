package app.bekindrewind

import androidx.compose.ui.window.ComposeUIViewController

// Called from Swift as ViewControllerKt.ViewController(); the name is the toolchain template's.
@Suppress("ktlint:standard:function-naming")
fun ViewController() = ComposeUIViewController { App() }

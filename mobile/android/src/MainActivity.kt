package com.pocketvcr

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.app.App
import com.pocketvcr.core.platform.launch.launchSwitches

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    // Every screen has a fixed ground, so the bar icons must not follow the system's dark theme. They are dark
    // for the paper screens, and a dark screen asks for pale ones itself.
    val darkIcons = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
    enableEdgeToEdge(statusBarStyle = darkIcons, navigationBarStyle = darkIcons)
    super.onCreate(savedInstanceState)
    val switches = intent.launchSwitches()
    setContent {
      App(switches, Modifier.semantics { testTagsAsResourceId = true })
    }
  }
}

@Preview
@Composable
private fun AppAndroidPreview() {
  App()
}

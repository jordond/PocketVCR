package app.bekindrewind

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import app.bekindrewind.di.AppGraph
import app.bekindrewind.feature.gallery.ui.KitGalleryScreen
import app.bekindrewind.feature.spike.ui.PlaybackSpikeScreen
import app.bekindrewind.ui.theme.Theme
import org.jetbrains.compose.reload.DevelopmentEntryPoint

@Composable
@Preview
@DevelopmentEntryPoint
fun App() {
  val graph = remember { AppGraph() }
  var spike by rememberSaveable { mutableStateOf(false) }
  Theme {
    if (spike) {
      PlaybackSpikeScreen(
        newPlayer = graph::tapePlayer,
        prober = graph.videoProber,
        onOpenGallery = { spike = false },
      )
    } else {
      KitGalleryScreen(onOpenSpike = { spike = true })
    }
  }
}

package app.bekindrewind

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.rememberVideoPicker
import app.bekindrewind.di.AppGraph
import app.bekindrewind.feature.deck.ui.PlayerModel
import app.bekindrewind.feature.deck.ui.PlayerScreen
import app.bekindrewind.feature.gallery.ui.KitGalleryScreen
import app.bekindrewind.feature.library.ui.EmptyShelfScreen
import app.bekindrewind.ui.theme.Theme
import org.jetbrains.compose.reload.DevelopmentEntryPoint

/**
 * Three screens switched by hand until navigation exists: the empty shelf, the player for a
 * picked video, and the kit gallery.
 */
@Composable
@Preview
@DevelopmentEntryPoint
fun App() {
  val graph = remember { AppGraph() }
  var playing by rememberSaveable(stateSaver = VideoRefSaver) { mutableStateOf<VideoRef?>(null) }
  var session by rememberSaveable { mutableIntStateOf(0) }
  var gallery by rememberSaveable { mutableStateOf(false) }
  val picker =
    rememberVideoPicker { video ->
      session++
      playing = video
    }

  Theme {
    val video = playing
    when {
      video != null -> {
        // A model per insert: one that has ejected has closed its player and cannot play again.
        val model = viewModel(key = "player-$session") { PlayerModel(video, graph.videoProber, graph.deckSessions) }
        PlayerScreen(model = model, onEjected = { playing = null })
      }
      gallery -> {
        KitGalleryScreen(onClose = { gallery = false })
      }
      else -> {
        EmptyShelfScreen(onAddVideo = picker::pick, onOpenGallery = { gallery = true })
      }
    }
  }
}

private const val FileKind = "file"
private const val UriKind = "uri"

private val VideoRefSaver =
  Saver<VideoRef?, List<String>>(
    save = { video ->
      when (video) {
        is VideoRef.File -> listOf(FileKind, video.path)
        is VideoRef.Uri -> listOf(UriKind, video.uri)
        null -> emptyList()
      }
    },
    restore = { (kind, value) ->
      when (kind) {
        FileKind -> VideoRef.File(value)
        UriKind -> VideoRef.Uri(value)
        else -> null
      }
    },
  )

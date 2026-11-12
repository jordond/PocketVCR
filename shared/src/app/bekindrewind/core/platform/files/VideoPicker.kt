package app.bekindrewind.core.platform.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.filmstrip.toVideoRef
import dev.jordond.filmstrip.filekit.compose.rememberMediaPickerLauncher

fun interface VideoPicker {
  fun pick()
}

/**
 * The system's video picker. [onPicked] is not called when the user dismisses it.
 *
 * On iOS the pick is a photo library asset when the app may read the library and a copy in the
 * app's storage when it may not. On web it is an object URL, which does not outlive the session.
 */
@Composable
expect fun rememberVideoPicker(onPicked: (VideoRef) -> Unit): VideoPicker

/** FileKit's picker, which hands back a file or a URI and nothing that names a library asset. */
@Composable
internal fun rememberFileVideoPicker(onPicked: (VideoRef) -> Unit): VideoPicker {
  val picked by rememberUpdatedState(onPicked)
  val launcher = rememberMediaPickerLauncher { media -> media?.source?.toVideoRef()?.let(picked) }
  return remember(launcher) { VideoPicker(launcher::launch) }
}

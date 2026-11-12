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
 * On iOS the pick is a temporary copy, and on web an object URL, so neither outlives the session.
 */
@Composable
fun rememberVideoPicker(onPicked: (VideoRef) -> Unit): VideoPicker {
  val picked by rememberUpdatedState(onPicked)
  val launcher = rememberMediaPickerLauncher { media -> media?.source?.toVideoRef()?.let(picked) }
  return remember(launcher) { VideoPicker(launcher::launch) }
}

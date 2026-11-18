package com.pocketvcr.core.platform.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.media.filmstrip.toVideoRef
import dev.jordond.filmstrip.filekit.toMediaSource
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher

interface VideoPicker {
  /**
   * Opens the picker. [limit] is how many videos still fit, at least 1, for the picker that can
   * be held to one. The others cannot, so more can come back than [limit] and the caller names
   * the ones that did not fit.
   */
  fun pick(limit: Int = 1)
}

fun VideoPicker(onPick: (limit: Int) -> Unit): VideoPicker =
  object : VideoPicker {
    override fun pick(limit: Int) = onPick(limit)
  }

/**
 * The system's video picker, which returns several videos in the order the system gives them.
 * [onPicked] is not called when the user dismisses it.
 *
 * On iOS the picks are photo library assets when the app may read the library and copies in the
 * app's storage when it may not. On web they are object URLs, which do not outlive the session.
 */
@Composable
expect fun rememberVideoPicker(onPicked: (List<VideoRef>) -> Unit): VideoPicker

/**
 * FileKit's picker, which hands back files or URIs and nothing that names a library asset. With
 * more than one video to pick it is in its multiple mode, with FileKit's maximum left unset so
 * that the caller can name the videos that did not fit, and with one it is in its single mode, so
 * that the system cannot hand back videos that would be dropped. Whether Android hands several back
 * in the order they were picked is not known.
 */
@Composable
internal fun rememberFileVideoPicker(onPicked: (List<VideoRef>) -> Unit): VideoPicker {
  val picked by rememberUpdatedState(onPicked)
  val handle = { files: List<PlatformFile>? ->
    val refs = files?.mapNotNull { it.toMediaSource().toVideoRef() }.orEmpty()
    if (refs.isNotEmpty()) picked(refs)
  }
  val several = rememberFilePickerLauncher(type = FileKitType.Video, mode = FileKitMode.Multiple()) { handle(it) }
  val single =
    rememberFilePickerLauncher(type = FileKitType.Video, mode = FileKitMode.Single) { handle(listOfNotNull(it)) }
  return remember(several, single) { VideoPicker { limit -> if (limit <= 1) single.launch() else several.launch() } }
}

package com.pocketvcr.core.platform.picker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.filmstrip.toVideoRef
import dev.jordond.filmstrip.filekit.toMediaSource
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher

internal interface VideoPicker {
  /**
   * Opens the picker for one video, or for any number when [several].
   */
  fun pick(several: Boolean = false)
}

internal fun VideoPicker(onPick: (several: Boolean) -> Unit): VideoPicker =
  object : VideoPicker {
    override fun pick(several: Boolean) = onPick(several)
  }

/**
 * Returns several videos in the order the system gives them, and does not call [onPicked] on dismiss.
 * On iOS the picks are library assets when the app may read the library and copies in app storage when
 * it may not. On web they are object URLs, which do not outlive the session.
 */
@Composable
internal expect fun rememberVideoPicker(onPicked: (List<VideoRef>) -> Unit): VideoPicker

/**
 * Runs FileKit's multiple mode with its maximum unset, or its single mode for one, so the system hands back
 * nothing that would be dropped. Android's order is not known.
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
  return remember(several, single) { VideoPicker { all -> if (all) several.launch() else single.launch() } }
}

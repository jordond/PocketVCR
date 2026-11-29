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
   * Opens the picker for [limit] more videos, at least 1: iOS takes 0 as no limit. Only a picker held to
   * one enforces [limit], so more can come back and the caller names those that did not fit.
   */
  fun pick(limit: Int = 1)
}

internal fun VideoPicker(onPick: (limit: Int) -> Unit): VideoPicker =
  object : VideoPicker {
    override fun pick(limit: Int) = onPick(limit)
  }

/**
 * Returns several videos in the order the system gives them, and does not call [onPicked] on dismiss.
 * On iOS the picks are library assets when the app may read the library and copies in app storage when
 * it may not. On web they are object URLs, which do not outlive the session.
 */
@Composable
internal expect fun rememberVideoPicker(onPicked: (List<VideoRef>) -> Unit): VideoPicker

/**
 * Runs FileKit's multiple mode with its maximum unset, so the caller names what did not fit, or its single
 * mode for one, so the system hands back nothing that would be dropped. Android's order is not known.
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

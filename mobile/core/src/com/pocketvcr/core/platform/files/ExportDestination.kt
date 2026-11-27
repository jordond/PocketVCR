package com.pocketvcr.core.platform.files

import androidx.compose.runtime.Composable
import com.pocketvcr.core.domain.tape.VideoRef

enum class Destination {
  Gallery,
  File,
  Share,

  /** The browser's download: it decides where the file goes, so nothing tells whether the user kept it. */
  Download,
}

sealed interface SaveResult {
  data object Saved : SaveResult

  data object Cancelled : SaveResult

  data class Failed(
    val reason: String?,
  ) : SaveResult
}

/**
 * Where a finished export can be put on this device. The outcome of [save] comes to the callback of
 * [rememberExportDestination], and a [Destination.Share] is reported [SaveResult.Saved] once the
 * share sheet is up, because the system does not say what the user did with it.
 */
interface ExportDestination {
  /** What this platform can do, in the order to offer it. */
  val offered: List<Destination>

  /**
   * Puts [output] at [to]. [name] is the file name without its extension. [output] is a
   * [VideoRef.File] everywhere but on web, where it is a [VideoRef.Uri] holding an object URL.
   */
  fun save(
    output: VideoRef,
    name: String,
    to: Destination,
  )
}

@Composable
expect fun rememberExportDestination(onResult: (Destination, SaveResult) -> Unit): ExportDestination

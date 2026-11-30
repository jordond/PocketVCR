package com.pocketvcr.core.platform.export

import androidx.compose.runtime.Composable
import com.pocketvcr.core.model.tape.video.VideoRef

internal enum class SaveDestination {
  Gallery,
  File,
  Share,

  // Instagram's story composer. Offered only where a story would be taken: see [InstagramStories].
  Story,

  // The browser decides where the file goes, so nothing tells whether the user kept it.
  Download,
}

internal sealed interface SaveOutcome {
  data object Saved : SaveOutcome

  data object Cancelled : SaveOutcome

  data class Failed(
    val reason: String?,
  ) : SaveOutcome
}

/**
 * Reports [save]'s outcome to [rememberExportDestination]'s callback. A [SaveDestination.Share] reports
 * [SaveOutcome.Saved] once the share sheet is up, since the system does not say what the user did.
 */
internal interface ExportDestination {
  /**
   * In the order to offer them.
   */
  val offered: List<SaveDestination>

  /**
   * [name] has no extension. [output] is a [VideoRef.Uri] holding an object URL on the web, else a [VideoRef.File].
   */
  fun save(
    output: VideoRef,
    name: String,
    to: SaveDestination,
  )
}

@Composable
internal expect fun rememberExportDestination(onResult: (SaveDestination, SaveOutcome) -> Unit): ExportDestination

package com.pocketvcr.core.platform.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.storage.FileExtensions

@Composable
internal actual fun rememberExportDestination(onResult: (SaveDestination, SaveOutcome) -> Unit): ExportDestination {
  val result by rememberUpdatedState(onResult)
  return remember {
    object : ExportDestination {
      override val offered: List<SaveDestination> = listOf(SaveDestination.Download)

      override fun save(
        output: VideoRef,
        name: String,
        to: SaveDestination,
      ) {
        val url = (output as? VideoRef.Uri)?.uri
        if (to != SaveDestination.Download || url == null) {
          result(to, SaveOutcome.Failed("This cannot be saved here."))
          return
        }
        clickDownloadLink(url, "$name.${FileExtensions.Mp4}")
        result(to, SaveOutcome.Saved)
      }
    }
  }
}

// The browser decides where a download goes, so nothing tells whether the user kept it.
@Suppress("UNUSED_PARAMETER")
private fun clickDownloadLink(
  url: String,
  fileName: String,
): Unit =
  js(
    """{
      const link = document.createElement('a');
      link.href = url;
      link.download = fileName;
      document.body.appendChild(link);
      link.click();
      link.remove();
    }""",
  )

package com.pocketvcr.core.platform.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.pocketvcr.core.domain.tape.VideoRef

@Composable
actual fun rememberExportDestination(onResult: (Destination, SaveResult) -> Unit): ExportDestination {
  val result by rememberUpdatedState(onResult)
  return remember {
    object : ExportDestination {
      override val offered: List<Destination> = listOf(Destination.Download)

      override fun save(
        output: VideoRef,
        name: String,
        to: Destination,
      ) {
        val url = (output as? VideoRef.Uri)?.uri
        if (to != Destination.Download || url == null) {
          result(to, SaveResult.Failed("This cannot be saved here."))
          return
        }
        clickDownloadLink(url, "$name.mp4")
        result(to, SaveResult.Saved)
      }
    }
  }
}

/** The browser decides where a download goes, so nothing tells whether the user kept it. */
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

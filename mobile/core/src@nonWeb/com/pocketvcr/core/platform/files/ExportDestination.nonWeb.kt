package com.pocketvcr.core.platform.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.pocketvcr.core.domain.tape.VideoRef
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.copyTo
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.compose.rememberFileSaverLauncher
import io.github.vinceglb.filekit.saveVideoToGallery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val ExportExtension = "mp4"

/**
 * The destinations every target that has files can do, which are the gallery and a file of the
 * user's choosing. [share] is the share sheet on the targets that have one.
 */
@Composable
internal fun rememberFileExportDestination(
  offered: List<Destination>,
  share: ((PlatformFile) -> Unit)?,
  onResult: (Destination, SaveResult) -> Unit,
): ExportDestination {
  val result by rememberUpdatedState(onResult)
  val scope = rememberCoroutineScope()
  var pending by remember { mutableStateOf<PlatformFile?>(null) }
  val saver =
    rememberFileSaverLauncher(
      dialogSettings = FileKitDialogSettings.createDefault(),
      onError = { result(Destination.File, SaveResult.Failed(it.message)) },
    ) { target ->
      val source = pending
      pending = null
      when {
        source == null -> {
          result(Destination.File, SaveResult.Failed(null))
        }
        target == null -> {
          result(Destination.File, SaveResult.Cancelled)
        }
        else -> {
          scope.launch {
            result(Destination.File, runSaving { source copyTo target })
          }
        }
      }
    }
  return remember(offered, share, saver) {
    object : ExportDestination {
      override val offered: List<Destination> = offered

      override fun save(
        output: VideoRef,
        name: String,
        to: Destination,
      ) {
        val file = (output as? VideoRef.File)?.let { PlatformFile(it.path) }
        if (file == null) {
          result(to, SaveResult.Failed("The export is not a file."))
          return
        }
        when (to) {
          Destination.Gallery -> {
            scope.launch {
              val saved = FileKit.saveVideoToGallery(file, "$name.$ExportExtension")
              result(to, saved.fold(onSuccess = { SaveResult.Saved }, onFailure = { failed(it) }))
            }
          }
          Destination.File -> {
            pending = file
            saver.launch(suggestedName = name, defaultExtension = ExportExtension)
          }
          Destination.Download -> {
            result(to, SaveResult.Failed("Only a browser downloads."))
          }
          Destination.Share -> {
            if (share == null) {
              result(to, SaveResult.Failed("This device cannot share."))
            } else {
              share(file)
              result(to, SaveResult.Saved)
            }
          }
        }
      }
    }
  }
}

private suspend fun runSaving(block: suspend () -> Unit): SaveResult =
  try {
    block()
    SaveResult.Saved
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (failure: Exception) {
    failed(failure)
  }

private fun failed(failure: Throwable): SaveResult = SaveResult.Failed(failure.message)

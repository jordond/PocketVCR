package com.pocketvcr.core.platform.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import co.touchlab.kermit.Logger
import com.pocketvcr.core.ktx.valueOnFailure
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.storage.FileExtensions
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.copyTo
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.compose.rememberFileSaverLauncher
import io.github.vinceglb.filekit.path
import io.github.vinceglb.filekit.saveVideoToGallery
import kotlinx.coroutines.launch

private const val ExportExtension = FileExtensions.Mp4
private val Log = Logger.withTag("ExportDestination")

/**
 * The gallery and a file of the user's choosing. [share] is the share sheet where there is one, and [story] hands
 * the file at a path to a story composer and says whether it was taken.
 */
@Composable
internal fun rememberFileExportDestination(
  offered: List<SaveDestination>,
  share: ((PlatformFile) -> Unit)?,
  onResult: (SaveDestination, SaveOutcome) -> Unit,
  story: (suspend (String) -> Boolean)? = null,
): ExportDestination {
  val result by rememberUpdatedState(onResult)
  val scope = rememberCoroutineScope()
  var pending by remember { mutableStateOf<PlatformFile?>(null) }
  val saver =
    rememberFileSaverLauncher(
      dialogSettings = FileKitDialogSettings.createDefault(),
      onError = { result(SaveDestination.File, SaveOutcome.Failed(it.message)) },
    ) { target ->
      val source = pending
      pending = null
      when {
        source == null -> {
          result(SaveDestination.File, SaveOutcome.Failed(null))
        }
        target == null -> {
          result(SaveDestination.File, SaveOutcome.Cancelled)
        }
        else -> {
          scope.launch {
            result(SaveDestination.File, runSaving { source copyTo target })
          }
        }
      }
    }
  return remember(offered, share, story, saver) {
    object : ExportDestination {
      override val offered: List<SaveDestination> = offered

      override fun save(
        output: VideoRef,
        name: String,
        to: SaveDestination,
      ) {
        val file = (output as? VideoRef.File)?.let { PlatformFile(it.path) }
        if (file == null) {
          result(to, SaveOutcome.Failed("The export is not a file."))
          return
        }
        when (to) {
          SaveDestination.Gallery -> {
            scope.launch {
              val saved = FileKit.saveVideoToGallery(file, "$name.$ExportExtension")
              result(to, saved.fold(onSuccess = { SaveOutcome.Saved }, onFailure = { failed(it) }))
            }
          }
          SaveDestination.File -> {
            pending = file
            saver.launch(suggestedName = name, defaultExtension = ExportExtension)
          }
          SaveDestination.Download -> {
            result(to, SaveOutcome.Failed("Only a browser downloads."))
          }
          SaveDestination.Story -> {
            if (story == null) {
              result(to, SaveOutcome.Failed("This device has no stories."))
            } else {
              // As a share: it is reported once the composer is asked for, since nothing says what the user did.
              scope.launch {
                val taken = story(file.path)
                result(to, if (taken) SaveOutcome.Saved else SaveOutcome.Failed("The story was not taken."))
              }
            }
          }
          SaveDestination.Share -> {
            if (share == null) {
              result(to, SaveOutcome.Failed("This device cannot share."))
            } else {
              share(file)
              result(to, SaveOutcome.Saved)
            }
          }
        }
      }
    }
  }
}

private suspend fun runSaving(block: suspend () -> Unit): SaveOutcome =
  valueOnFailure(Log, "Could not save the copy", onFailure = ::failed) {
    block()
    SaveOutcome.Saved
  }

private fun failed(failure: Throwable): SaveOutcome = SaveOutcome.Failed(failure.message)

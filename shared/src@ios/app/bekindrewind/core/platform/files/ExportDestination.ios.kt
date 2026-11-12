package app.bekindrewind.core.platform.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import io.github.vinceglb.filekit.dialogs.compose.rememberShareFileLauncher

private val Offered = listOf(Destination.Gallery, Destination.File, Destination.Share)

@Composable
actual fun rememberExportDestination(onResult: (Destination, SaveResult) -> Unit): ExportDestination {
  val result by rememberUpdatedState(onResult)
  val launcher = rememberShareFileLauncher(onError = { result(Destination.Share, SaveResult.Failed(it.message)) })
  return rememberFileExportDestination(Offered, remember(launcher) { launcher::launch }, onResult)
}

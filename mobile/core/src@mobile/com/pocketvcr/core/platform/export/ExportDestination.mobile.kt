package com.pocketvcr.core.platform.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import io.github.vinceglb.filekit.dialogs.compose.rememberShareFileLauncher

private val Offered = listOf(SaveDestination.Gallery, SaveDestination.File, SaveDestination.Share)

@Composable
internal actual fun rememberExportDestination(onResult: (SaveDestination, SaveOutcome) -> Unit): ExportDestination {
  val result by rememberUpdatedState(onResult)
  val launcher = rememberShareFileLauncher(onError = { result(SaveDestination.Share, SaveOutcome.Failed(it.message)) })
  return rememberFileExportDestination(Offered, remember(launcher) { launcher::launch }, onResult)
}

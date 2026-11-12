package app.bekindrewind.core.platform.files

import androidx.compose.runtime.Composable

private val Offered = listOf(Destination.Gallery, Destination.File)

@Composable
actual fun rememberExportDestination(onResult: (Destination, SaveResult) -> Unit): ExportDestination =
  rememberFileExportDestination(Offered, share = null, onResult = onResult)

package com.pocketvcr.core.platform.export

import androidx.compose.runtime.Composable

private val Offered = listOf(SaveDestination.Gallery, SaveDestination.File)

@Composable
internal actual fun rememberExportDestination(onResult: (SaveDestination, SaveOutcome) -> Unit): ExportDestination =
  rememberFileExportDestination(Offered, share = null, onResult = onResult)

package com.pocketvcr.ui.copy

import androidx.compose.runtime.Composable
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_quality_4k
import com.pocketvcr.resources.export_quality_high
import com.pocketvcr.resources.export_quality_low
import com.pocketvcr.resources.export_quality_medium
import org.jetbrains.compose.resources.stringResource

/**
 * Names 2160 the way a phone's camera does. The other qualities are named in plain words, as the copy's size in
 * pixels is under the preview.
 */
@Composable
internal fun ExportQuality.label(): String =
  stringResource(
    when (this) {
      ExportQuality.P480 -> Res.string.export_quality_low
      ExportQuality.P720 -> Res.string.export_quality_medium
      ExportQuality.P1080 -> Res.string.export_quality_high
      ExportQuality.P2160 -> Res.string.export_quality_4k
    },
  )

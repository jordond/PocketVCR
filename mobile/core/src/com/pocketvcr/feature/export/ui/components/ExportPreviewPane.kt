package com.pocketvcr.feature.export.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.designsystem.kit.foundation.OutlineOverlay
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_preview
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.hardware.television.BlueScreen

private const val TelevisionAspect = 4f / 3f
private const val TagTiltDegrees = -4f

/**
 * The blue screen stands in until the frame is rendered. The tag keeps the preview from being taken for the player.
 */
@Composable
internal fun ExportPreviewPane(
  picture: ImageBitmap?,
  modifier: Modifier = Modifier,
) {
  val shape = Theme.shapes.sm
  Box(modifier.aspectRatio(TelevisionAspect)) {
    Box(Modifier.matchParentSize().clip(shape)) {
      if (picture == null) {
        BlueScreen(Modifier.fillMaxSize())
      } else {
        Image(
          bitmap = picture,
          contentDescription = null,
          modifier = Modifier.fillMaxSize().background(HardwareColors.slot),
          contentScale = ContentScale.Fit,
        )
      }
      OutlineOverlay(shape)
    }
    Tag(
      text = Res.string.export_preview,
      modifier = Modifier.align(Alignment.BottomStart).offset(x = -Theme.spacing.xxs, y = Theme.spacing.xs),
      tiltDegrees = TagTiltDegrees,
    )
  }
}

@Preview
@Composable
private fun ExportPreviewPanePreview() {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    Box {
      ExportPreviewPane(picture = null, modifier = Modifier.width(Theme.sizes.exportTapeBeside))
    }
  }
}

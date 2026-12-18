package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.feature.export.ui.components.ExportPreviewStage
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DrawnPictureTest {
  @Test
  fun previewStage_keepsTheLastPictureUntilItDrawsANewOne() {
    val old = ImageBitmap(4, 4)
    val new = ImageBitmap(4, 4)
    val drawn = DrawnPictures {}
    var picture by mutableStateOf<ImageBitmap?>(old)
    val scene =
      ImageComposeScene(width = 400, height = 400) {
        PreviewTheme(fillWindow = false) {
          CompositionLocalProvider(LocalDrawnPictures provides drawn) { ExportPreviewStage(picture, aspect = 1f) }
        }
      }
    try {
      scene.render()
      assertFalse(drawn.isFree(old, round = 0))

      picture = null
      Snapshot.sendApplyNotifications()
      scene.render(nanoTime = 16_000_000)
      assertFalse(drawn.isFree(old, round = 0))

      picture = new
      Snapshot.sendApplyNotifications()
      scene.render(nanoTime = 32_000_000)
      assertTrue(drawn.isFree(old, round = 0))
      assertFalse(drawn.isFree(new, round = 0))
    } finally {
      scene.close()
    }
  }
}

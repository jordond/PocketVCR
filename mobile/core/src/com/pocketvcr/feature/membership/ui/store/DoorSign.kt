package com.pocketvcr.feature.membership.ui.store

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.store_open

private const val DoorSignTilt = 4f

// In widths of its cord.
private const val NailSize = 1.5f

@Composable
internal fun DoorSign(modifier: Modifier = Modifier) {
  val color = Theme.colors.outline
  val cord = Theme.borders.thin
  Column(
    modifier.rotate(DoorSignTilt).clearAndSetSemantics {},
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Canvas(Modifier.size(Theme.sizes.doorSignHook)) {
      val line = cord.toPx()
      val nail = Offset(size.width / 2f, line * NailSize)
      drawLine(color, nail, Offset(line, size.height), strokeWidth = line)
      drawLine(color, nail, Offset(size.width - line, size.height), strokeWidth = line)
      drawCircle(color, line * NailSize, nail)
    }
    Tag(Res.string.store_open, color = Theme.colors.surface, contentColor = Theme.colors.primaryText)
  }
}

@Preview
@Composable
private fun DoorSignPreview() {
  PreviewTheme(Ground.Till, fillWindow = false) { DoorSign() }
}

@LargeTextPreview
@Composable
private fun DoorSignLargeTextPreview() {
  PreviewTheme(Ground.Till, fillWindow = false) { DoorSign() }
}

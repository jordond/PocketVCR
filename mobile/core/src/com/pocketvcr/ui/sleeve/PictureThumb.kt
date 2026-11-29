package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

@Composable
internal fun PictureThumb(
  picture: ImageBitmap?,
  modifier: Modifier = Modifier,
  colorFilter: ColorFilter? = null,
) {
  Box(
    modifier
      .size(Theme.sizes.contentsThumb)
      .background(Theme.colors.contentMuted)
      .border(Theme.borders.thin, Theme.colors.outline),
  ) {
    if (picture != null) {
      Image(
        bitmap = picture,
        contentDescription = null,
        modifier = Modifier.matchParentSize(),
        contentScale = ContentScale.Crop,
        colorFilter = colorFilter,
      )
    }
  }
}

private class PictureThumbProvider : PreviewParameterProvider<Ground> {
  override val values = sequenceOf(Ground.Night, Ground.Aisle, Ground.Paper)
}

@Preview
@Composable
private fun PictureThumbPreview(
  @PreviewParameter(PictureThumbProvider::class) ground: Ground,
) {
  PreviewTheme(ground = ground, fillWindow = false) {
    PictureThumb(picture = null)
  }
}

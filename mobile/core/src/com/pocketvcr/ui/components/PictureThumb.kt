package com.pocketvcr.ui.components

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
import com.pocketvcr.ui.theme.Theme

/** A video's or a tape's picture at the size the lists show it. The frame stays when there is no [picture]. */
@Composable
fun PictureThumb(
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

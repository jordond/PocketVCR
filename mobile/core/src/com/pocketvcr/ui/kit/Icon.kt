package com.pocketvcr.ui.kit

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import com.composeunstyled.UnstyledIcon
import com.pocketvcr.ui.theme.LocalContentColor
import com.pocketvcr.ui.theme.Theme

@Composable
fun Icon(
  icon: ImageVector,
  contentDescription: String? = null,
  modifier: Modifier = Modifier,
  tint: Color = Color.Unspecified,
  size: Dp = Theme.sizes.iconMedium,
) {
  UnstyledIcon(
    imageVector = icon,
    contentDescription = contentDescription,
    tint = tint.takeOrElse { LocalContentColor.current },
    modifier = modifier.size(size),
  )
}

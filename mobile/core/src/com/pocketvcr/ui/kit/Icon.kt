package com.pocketvcr.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.composeunstyled.UnstyledIcon
import com.pocketvcr.ui.icons.Icons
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

@Preview
@Composable
private fun IconPreview() {
  Theme {
    Row(
      modifier = Modifier.background(Theme.colors.ground).padding(Theme.spacing.md),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
      Icon(Icons.Play)
      Icon(Icons.Settings, tint = Theme.colors.primaryText)
      Icon(Icons.Check, size = Theme.sizes.iconSmall)
      Icon(Icons.Eject, tint = Theme.colors.contentMuted, size = Theme.sizes.iconPlay)
    }
  }
}

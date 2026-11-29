package com.pocketvcr.designsystem.kit.button

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.composeunstyled.UnstyledIcon
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalContentColor
import com.pocketvcr.designsystem.theme.Sizes
import com.pocketvcr.designsystem.theme.Theme

@Composable
internal fun Icon(
  icon: ImageVector,
  modifier: Modifier = Modifier,
  contentDescription: String? = null,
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

private class PreviewIcon(
  val icon: ImageVector,
  val tinted: Boolean = false,
  val size: (Sizes) -> Dp = { it.iconMedium },
  val ground: Ground = Ground.Paper,
)

private class IconProvider : PreviewParameterProvider<PreviewIcon> {
  override val values =
    sequenceOf(
      PreviewIcon(Icons.Play),
      PreviewIcon(Icons.Settings, tinted = true),
      PreviewIcon(Icons.Check, size = { it.iconSmall }),
      PreviewIcon(Icons.Eject, size = { it.iconPlay }),
      PreviewIcon(Icons.Play, ground = Ground.Night),
      PreviewIcon(Icons.Store, ground = Ground.Till),
    )
}

@Preview
@Composable
private fun IconPreview(
  @PreviewParameter(IconProvider::class) icon: PreviewIcon,
) {
  PreviewTheme(icon.ground, fillWindow = false) {
    Icon(
      icon.icon,
      tint = if (icon.tinted) Theme.colors.primaryText else Color.Unspecified,
      size = icon.size(Theme.sizes),
    )
  }
}

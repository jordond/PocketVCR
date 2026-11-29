package com.pocketvcr.ui.print

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.IconButton
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import org.jetbrains.compose.resources.stringResource

/**
 * Raises the button off its ground. A screen on the night ground, or one whose header sits flat, passes [elevation]
 * `none`. A screen with two ways back at once tells them apart by [label].
 */
@Composable
internal fun BackButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  label: String = stringResource(Res.string.action_back),
  elevation: Dp = Theme.elevation.sm,
) {
  IconButton(
    icon = Icons.Back,
    contentDescription = label,
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    elevation = elevation,
  )
}

private class PreviewBackButton(
  val ground: Ground,
  val enabled: Boolean = true,
  val flat: Boolean = false,
)

private class BackButtonProvider : PreviewParameterProvider<PreviewBackButton> {
  override val values =
    sequenceOf(
      PreviewBackButton(Ground.Counter),
      PreviewBackButton(Ground.Aisle),
      PreviewBackButton(Ground.Till),
      PreviewBackButton(Ground.Till, enabled = false),
      PreviewBackButton(Ground.Night, flat = true),
    )
}

@Preview
@Composable
private fun BackButtonPreview(
  @PreviewParameter(BackButtonProvider::class) back: PreviewBackButton,
) {
  PreviewTheme(ground = back.ground, fillWindow = false) {
    BackButton(
      onClick = {},
      enabled = back.enabled,
      elevation = if (back.flat) Theme.elevation.none else Theme.elevation.sm,
    )
  }
}

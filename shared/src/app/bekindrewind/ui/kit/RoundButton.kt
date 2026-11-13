package app.bekindrewind.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import app.bekindrewind.ui.theme.ShadowCast
import app.bekindrewind.ui.theme.Theme
import com.composeunstyled.UnstyledButton

/**
 * [latched] holds the button down on its shadow without a touch, the way a deck's key stays down
 * while its mode runs. [lit] marks the key of the mode that is running: its face takes the primary
 * colour and its ring is heavier, so it reads at a glance among keys that are only at rest.
 */
@Composable
fun RoundButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  fill: Color = Theme.colors.surface,
  size: Dp = Theme.sizes.transport,
  iconSize: Dp = Theme.sizes.iconMedium,
  enabled: Boolean = true,
  latched: Boolean = false,
  lit: Boolean = false,
  iconModifier: Modifier = Modifier,
  interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
  val focused by interactionSource.collectIsFocusedAsState()
  val press = rememberPressProgress(interactionSource, latched)

  val colors = Theme.colors
  val shape = Theme.shapes.circle
  val lit = lit && enabled
  val face =
    when {
      !enabled -> colors.surface
      lit -> colors.primary
      else -> fill
    }
  val outline =
    when {
      !enabled -> colors.contentMuted
      focused -> colors.focusRing
      else -> colors.outline
    }

  UnstyledButton(
    onClick = onClick,
    enabled = enabled,
    interactionSource = interactionSource,
    indication = null,
    modifier =
      modifier
        .size(size)
        .then(
          if (enabled) {
            Modifier.pressIntoShadow(
              progress = press,
              elevation = Theme.elevation.sm,
              shape = shape,
              shadowColor = colors.shadow,
              cast = ShadowCast.Below,
            )
          } else {
            Modifier
          },
        ).clip(shape)
        .background(face, shape)
        .border(if (lit) Theme.borders.bold else Theme.borders.regular, outline, shape),
  ) {
    Icon(
      icon = icon,
      contentDescription = contentDescription,
      modifier = iconModifier,
      tint = if (enabled) colors.contentFor(face) else colors.contentMuted,
      size = iconSize,
    )
  }
}

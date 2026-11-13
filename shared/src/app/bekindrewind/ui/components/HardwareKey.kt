package app.bekindrewind.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import app.bekindrewind.ui.kit.Icon
import app.bekindrewind.ui.kit.rememberPressProgress
import app.bekindrewind.ui.theme.Theme

/** The light bar above a hardware key's icon. */
enum class KeyLight {
  Off,
  On,

  /** The deck is holding the key's mode, as in pause. */
  Blinking,
}

/**
 * A key on the deck's front panel. It is hardware, so it is drawn in the hardware colours
 * and not as a print button: a dark rectangular cap that sits proud of the panel on a lip and
 * travels down onto it when pressed.
 *
 * [latched] holds the key down without a touch, while its mode runs or while the deck has not
 * accepted it yet. [light] is the bar above the icon, or null for a key that has none. The key
 * takes its size from [modifier].
 */
@Composable
fun HardwareKey(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  light: KeyLight? = null,
  latched: Boolean = false,
  enabled: Boolean = true,
  iconModifier: Modifier = Modifier,
  interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
  val focused by interactionSource.collectIsFocusedAsState()
  val press = rememberPressProgress(interactionSource, latched)
  val shape = Theme.shapes.xs
  val travel = Theme.elevation.sm
  val blink = if (light == KeyLight.Blinking) rememberPausedBlink() else null

  Column(
    modifier =
      modifier
        .padding(bottom = travel)
        .drawBehind {
          val lip = shape.createOutline(size, layoutDirection, this)
          translate(top = travel.toPx()) { drawOutline(lip, HardwareColors.slot) }
        }.graphicsLayer { translationY = travel.toPx() * press.value }
        .drawBehind {
          val cap = shape.createOutline(size, layoutDirection, this)
          drawOutline(cap, lerp(HardwareColors.shellRaised, HardwareColors.shellDetail, press.value.coerceIn(0f, 1f)))
        }.border(
          width = Theme.borders.thin,
          color = if (focused) Theme.colors.focusRing else HardwareColors.shellOutline,
          shape = shape,
        ).clickable(
          interactionSource = interactionSource,
          indication = null,
          enabled = enabled,
          role = Role.Button,
          onClick = onClick,
        ),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    if (light != null) {
      Spacer(
        Modifier
          .size(width = Theme.sizes.hardwareKeyLight, height = Theme.borders.regular)
          .graphicsLayer { alpha = blink?.invoke() ?: 1f }
          .background(
            if (light == KeyLight.Off ||
              !enabled
            ) {
              HardwareColors.shellDetail
            } else {
              HardwareColors.displayGlow
            },
          ),
      )
    }
    Icon(
      icon = icon,
      contentDescription = contentDescription,
      modifier = iconModifier,
      tint = if (enabled) HardwareColors.hub else HardwareColors.shellEmboss,
    )
  }
}

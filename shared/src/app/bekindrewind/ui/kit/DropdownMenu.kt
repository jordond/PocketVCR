package app.bekindrewind.ui.kit

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.theme.LocalContentColor
import app.bekindrewind.ui.theme.Motion
import app.bekindrewind.ui.theme.Theme
import app.bekindrewind.ui.theme.offsetShadow
import com.composeunstyled.DropdownMenuPanel
import com.composeunstyled.UnstyledDropdownMenu
import com.composeunstyled.UnstyledDropdownMenuItem

@Composable
fun DropdownMenu(
  expanded: Boolean,
  onExpandedChange: (Boolean) -> Unit,
  anchor: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val colors = Theme.colors
  val shape = Theme.shapes.sm
  val elevation = Theme.elevation.sm
  val density = LocalDensity.current
  var anchorWidth by remember { mutableStateOf(0.dp) }

  UnstyledDropdownMenu(
    expanded = expanded,
    onExpandedChange = onExpandedChange,
    modifier = modifier,
    sideOffset = Theme.spacing.xs,
    panel = {
      DropdownMenuPanel(
        // The panel is its own window, clipped to its bounds: the padding is where the
        // offset shadow is drawn.
        modifier = Modifier.padding(end = elevation, bottom = elevation),
        enter = fadeIn(tween(Motion.Fast)),
        exit = fadeOut(tween(Motion.Fast)),
      ) {
        CompositionLocalProvider(LocalContentColor provides colors.content) {
          Column(
            modifier =
              Modifier
                .width(IntrinsicSize.Max)
                .widthIn(min = anchorWidth)
                .offsetShadow(elevation, shape, colors.shadow)
                .clip(shape)
                .background(colors.surface, shape)
                .border(Theme.borders.regular, colors.outline, shape)
                .padding(Theme.borders.regular)
                .padding(vertical = Theme.spacing.xs),
          ) {
            content()
          }
        }
      }
    },
    anchor = {
      Box(Modifier.onSizeChanged { anchorWidth = with(density) { it.width.toDp() } }) { anchor() }
    },
  )
}

/** A [selected] of null is an item that is not one of a set of choices, with no slot for the check. */
@Composable
fun DropdownMenuItem(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: ImageVector? = null,
  enabled: Boolean = true,
  selected: Boolean? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val focused by interactionSource.collectIsFocusedAsState()

  val colors = Theme.colors
  val active = enabled && (pressed || focused)
  val contentColor =
    when {
      !enabled -> colors.contentMuted
      active -> colors.onHighlight
      else -> colors.content
    }

  UnstyledDropdownMenuItem(
    onClick = onClick,
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = Theme.sizes.touchTarget)
        .background(if (active) colors.highlight else Color.Transparent),
    enabled = enabled,
    interactionSource = interactionSource,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.md),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (leadingIcon != null) {
        Icon(leadingIcon, tint = contentColor, size = Theme.sizes.iconSmall)
      }
      Text(text, color = contentColor, style = Theme.typography.label, maxLines = 1, modifier = Modifier.weight(1f))
      if (selected != null) {
        Box(Modifier.size(Theme.sizes.iconSmall)) {
          if (selected) Icon(Icons.Check, tint = contentColor, size = Theme.sizes.iconSmall)
        }
      }
    }
  }
}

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
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val press = rememberPressProgress(interactionSource)

    val colors = Theme.colors
    val shape = Theme.shapes.circle
    val face = if (enabled) fill else colors.surface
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
                .border(Theme.borders.regular, outline, shape),
    ) {
        Icon(
            icon = icon,
            contentDescription = contentDescription,
            tint = if (enabled) colors.contentFor(face) else colors.contentMuted,
            size = iconSize,
        )
    }
}

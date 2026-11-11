package app.bekindrewind.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import app.bekindrewind.ui.theme.Theme
import com.composeunstyled.UnstyledButton

@Composable
fun IconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val pressed by interactionSource.collectIsPressedAsState()

    val colors = Theme.colors
    val shape = Theme.shapes.circle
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
        modifier = modifier.size(Theme.sizes.touchTarget),
    ) {
        Box(
            modifier =
                Modifier
                    .size(Theme.sizes.controlSmall)
                    .background(if (pressed) colors.surface else Color.Transparent, shape)
                    .border(Theme.borders.regular, outline, shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon = icon,
                contentDescription = contentDescription,
                tint = if (enabled) colors.content else colors.contentMuted,
            )
        }
    }
}

package app.bekindrewind.ui.kit

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import app.bekindrewind.ui.theme.Theme

/**
 * An outline drawn over its siblings. `Modifier.border` on the container is painted before the
 * children, so a child that fills the container would cover it.
 */
@Composable
internal fun BoxScope.OutlineOverlay(
    shape: Shape,
    color: Color = Theme.colors.outline,
    width: Dp = Theme.borders.regular,
) {
    Box(Modifier.matchParentSize().border(width, color, shape))
}

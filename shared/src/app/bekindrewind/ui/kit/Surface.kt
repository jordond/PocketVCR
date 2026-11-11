package app.bekindrewind.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import app.bekindrewind.ui.theme.LocalContentColor
import app.bekindrewind.ui.theme.ShadowCast
import app.bekindrewind.ui.theme.Theme
import app.bekindrewind.ui.theme.offsetShadow

@Composable
fun Surface(
    modifier: Modifier = Modifier,
    shape: Shape = Theme.shapes.sm,
    color: Color = Theme.colors.surface,
    contentColor: Color = Theme.colors.contentFor(color),
    borderWidth: Dp = Theme.borders.regular,
    borderColor: Color = Theme.colors.outline,
    elevation: Dp = Theme.elevation.none,
    shadowColor: Color = Theme.colors.shadow,
    shadowCast: ShadowCast = ShadowCast.Diagonal,
    content: @Composable BoxScope.() -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Box(
            modifier =
                modifier
                    .offsetShadow(elevation, shape, shadowColor, shadowCast)
                    .clip(shape)
                    .background(color, shape)
                    .border(borderWidth, borderColor, shape),
            propagateMinConstraints = true,
            content = content,
        )
    }
}

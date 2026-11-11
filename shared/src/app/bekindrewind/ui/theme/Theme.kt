package app.bekindrewind.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember

object Theme {
    val ground: Ground
        @ReadOnlyComposable @Composable
        get() = LocalGround.current

    val colors: Colors
        @ReadOnlyComposable @Composable
        get() = LocalColors.current

    val typography: Typography
        @ReadOnlyComposable @Composable
        get() = LocalTypography.current

    val shapes: Shapes
        @ReadOnlyComposable @Composable
        get() = LocalShapes.current

    val spacing: Spacing
        @ReadOnlyComposable @Composable
        get() = LocalSpacing.current

    val sizes: Sizes
        @ReadOnlyComposable @Composable
        get() = LocalSizes.current

    val borders: Borders
        @ReadOnlyComposable @Composable
        get() = LocalBorders.current

    val elevation: Elevation
        @ReadOnlyComposable @Composable
        get() = LocalElevation.current
}

@Composable
fun Theme(
    ground: Ground = Ground.Paper,
    shapes: Shapes = DefaultShapes,
    spacing: Spacing = DefaultSpacing,
    sizes: Sizes = DefaultSizes,
    borders: Borders = DefaultBorders,
    elevation: Elevation = DefaultElevation,
    content: @Composable () -> Unit,
) {
    val colors = ground.colors
    val typography = provideTypography()

    CompositionLocalProvider(
        LocalGround provides ground,
        LocalColors provides colors,
        LocalTypography provides typography,
        LocalShapes provides shapes,
        LocalSpacing provides spacing,
        LocalSizes provides sizes,
        LocalBorders provides borders,
        LocalElevation provides elevation,
        LocalContentColor provides colors.content,
        LocalIndication provides remember(colors) { PressFill(colors.surface) },
        LocalTextStyle provides typography.body,
        content = content,
    )
}

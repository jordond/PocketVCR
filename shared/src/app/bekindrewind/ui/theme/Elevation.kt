package app.bekindrewind.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class Elevation(
    val none: Dp = 0.dp,
    val sm: Dp = 4.dp,
    val md: Dp = 5.dp,
    val lg: Dp = 8.dp,
)

internal val DefaultElevation = Elevation()

enum class ShadowCast {
    Diagonal,
    Below,
}

fun Modifier.offsetShadow(
    elevation: Dp,
    shape: Shape,
    color: Color,
    cast: ShadowCast = ShadowCast.Diagonal,
): Modifier =
    if (elevation <= 0.dp) {
        this
    } else {
        drawBehind {
            val distance = elevation.toPx()
            val outline = shape.createOutline(size, layoutDirection, this)
            translate(
                left = if (cast == ShadowCast.Diagonal) distance else 0f,
                top = distance,
            ) {
                drawOutline(outline, color)
            }
        }
    }

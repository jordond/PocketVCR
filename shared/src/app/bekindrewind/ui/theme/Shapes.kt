package app.bekindrewind.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

@Immutable
data class Shapes(
    val xs: Shape = RoundedCornerShape(4.dp),
    val sm: Shape = RoundedCornerShape(10.dp),
    val md: Shape = RoundedCornerShape(16.dp),
    val lg: Shape = RoundedCornerShape(26.dp),
    val screen: Shape = RoundedCornerShape(22.dp),
    val pill: Shape = RoundedCornerShape(percent = 50),
    val circle: Shape = CircleShape,
    val sheet: Shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
)

internal val DefaultShapes = Shapes()

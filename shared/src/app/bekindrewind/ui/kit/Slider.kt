package app.bekindrewind.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.bekindrewind.ui.theme.Theme
import com.composeunstyled.UnstyledSlider

@Composable
fun Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    contentDescription: String? = null,
) {
    val colors = Theme.colors
    val trackShape = Theme.shapes.pill
    val thumbShape = Theme.shapes.circle
    val outline = if (enabled) colors.outline else colors.contentMuted

    UnstyledSlider(
        value = value,
        onValueChange = onValueChange,
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = Theme.sizes.touchTarget)
                .then(
                    if (contentDescription != null) {
                        Modifier.semantics { this.contentDescription = contentDescription }
                    } else {
                        Modifier
                    },
                ),
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        track = { state ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(Theme.sizes.sliderTrack)
                    .clip(trackShape)
                    .background(colors.surface),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(state.fraction)
                        .background(if (enabled) colors.secondary else colors.contentMuted),
                )
                OutlineOverlay(trackShape, color = outline)
            }
        },
        thumb = { state ->
            Box(
                Modifier
                    .size(Theme.sizes.sliderThumb)
                    .background(if (enabled) colors.highlight else colors.surface, thumbShape)
                    .border(
                        Theme.borders.regular,
                        if (state.isFocused && enabled) colors.focusRing else outline,
                        thumbShape,
                    ),
            )
        },
    )
}

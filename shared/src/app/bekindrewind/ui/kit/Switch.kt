package app.bekindrewind.ui.kit

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import app.bekindrewind.ui.theme.Motion
import app.bekindrewind.ui.theme.Theme
import com.composeunstyled.Thumb
import com.composeunstyled.Track
import com.composeunstyled.UnstyledSwitch

@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    val colors = Theme.colors
    val trackShape = Theme.shapes.pill
    val thumbShape = Theme.shapes.circle
    val outline =
        when {
            !enabled -> colors.contentMuted
            focused -> colors.focusRing
            else -> colors.outline
        }
    val trackFill = if (checked && enabled) colors.primary else colors.surface
    val thumbFill =
        when {
            !enabled -> colors.contentMuted
            checked -> colors.onPrimary
            else -> colors.content
        }

    UnstyledSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.heightIn(min = Theme.sizes.touchTarget).wrapContentSize(),
        enabled = enabled,
        interactionSource = interactionSource,
        accessibilityLabel = contentDescription,
    ) {
        Track(
            modifier =
                Modifier
                    .size(Theme.sizes.switchTrackWidth, Theme.sizes.switchTrackHeight)
                    .clip(trackShape)
                    .background(trackFill, trackShape)
                    .border(Theme.borders.regular, outline, trackShape)
                    .padding(Theme.borders.regular * 2),
        ) {
            Thumb(
                modifier =
                    Modifier
                        .size(Theme.sizes.switchThumb)
                        .background(thumbFill, thumbShape)
                        .border(Theme.borders.thin, outline, thumbShape),
                animationSpec = tween(Motion.Base, easing = Motion.EaseOut),
            )
        }
    }
}

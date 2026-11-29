package com.pocketvcr.designsystem.kit.input

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.LayoutDirection
import com.composeunstyled.UnstyledSlider
import com.pocketvcr.designsystem.kit.foundation.OutlineOverlay
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

@Composable
internal fun Slider(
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
  val fill = if (enabled) colors.secondary else colors.contentMuted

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
        // The fill is drawn, so dragging the thumb redraws the track without recomposing it.
        Spacer(
          Modifier.fillMaxSize().drawBehind {
            val filled = size.width * state.fraction
            drawRect(
              color = fill,
              topLeft = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - filled else 0f, 0f),
              size = Size(filled, size.height),
            )
          },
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

private class PreviewSlider(
  val value: Float,
  val enabled: Boolean = true,
  val steps: Int = 0,
  val ground: Ground = Ground.Paper,
)

private class SliderProvider : PreviewParameterProvider<PreviewSlider> {
  override val values =
    sequenceOf(
      PreviewSlider(value = 0.3f),
      PreviewSlider(value = 0.5f, steps = 3),
      PreviewSlider(value = 0.7f, enabled = false),
      PreviewSlider(value = 0.3f, ground = Ground.Night),
      PreviewSlider(value = 0.3f, ground = Ground.Counter),
    )
}

@Preview
@Composable
private fun SliderPreview(
  @PreviewParameter(SliderProvider::class) slider: PreviewSlider,
) {
  PreviewTheme(slider.ground, fillWindow = false) {
    var value by remember { mutableFloatStateOf(slider.value) }
    Slider(
      value = value,
      onValueChange = { value = it },
      enabled = slider.enabled,
      steps = slider.steps,
    )
  }
}

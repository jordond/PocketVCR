package com.pocketvcr.designsystem.kit.input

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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.composeunstyled.Thumb
import com.composeunstyled.Track
import com.composeunstyled.UnstyledSwitch
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme

@Composable
internal fun Switch(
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

private class PreviewSwitch(
  val checked: Boolean,
  val enabled: Boolean = true,
  val ground: Ground = Ground.Paper,
)

private class SwitchProvider : PreviewParameterProvider<PreviewSwitch> {
  override val values =
    sequenceOf(
      PreviewSwitch(checked = false),
      PreviewSwitch(checked = true),
      PreviewSwitch(checked = false, enabled = false),
      PreviewSwitch(checked = true, enabled = false),
      PreviewSwitch(checked = true, ground = Ground.Night),
      PreviewSwitch(checked = true, ground = Ground.Counter),
    )
}

@Preview
@Composable
private fun SwitchPreview(
  @PreviewParameter(SwitchProvider::class) switch: PreviewSwitch,
) {
  PreviewTheme(switch.ground, fillWindow = false) {
    Switch(checked = switch.checked, onCheckedChange = {}, enabled = switch.enabled)
  }
}

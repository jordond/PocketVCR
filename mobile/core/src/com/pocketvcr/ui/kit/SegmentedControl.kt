package com.pocketvcr.ui.kit

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.composeunstyled.TabList
import com.composeunstyled.UnstyledTab
import com.composeunstyled.UnstyledTabGroup
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme

/** Segments share the width equally, which is what lets the filled segment slide between them. */
@Composable
fun <T> SegmentedControl(
  value: T,
  onValueChange: (T) -> Unit,
  options: List<T>,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  label: @Composable (T) -> String,
) {
  val colors = Theme.colors
  val shape = Theme.shapes.pill
  val selectedIndex = options.indexOf(value).coerceAtLeast(0)
  val position =
    animateFloatAsState(
      targetValue = selectedIndex.toFloat(),
      animationSpec = Motion.Clunk,
      label = "SegmentPosition",
    )
  val segmentFill = if (enabled) colors.primary else colors.contentMuted

  UnstyledTabGroup(
    selectedTab = value,
    onSelectedTabChange = onValueChange,
    tabs = options,
    modifier = modifier,
  ) {
    TabList(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(Theme.sizes.controlSmall)
          .clip(shape)
          .background(colors.surface),
    ) {
      Box(Modifier.fillMaxSize()) {
        Row(
          modifier =
            Modifier.fillMaxSize().drawBehind {
              val segmentWidth = size.width / options.size.coerceAtLeast(1)
              drawRect(
                color = segmentFill,
                topLeft = Offset(position.value * segmentWidth, 0f),
                size = Size(segmentWidth, size.height),
              )
            },
        ) {
          options.forEach { option ->
            key(option) {
              UnstyledTab(
                key = option,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                enabled = enabled,
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = label(option),
                  modifier = Modifier.padding(horizontal = Theme.spacing.xs),
                  color =
                    when {
                      !selected -> colors.content
                      enabled -> colors.onPrimary
                      else -> colors.surface
                    },
                  style = Theme.typography.buttonSmall,
                  overflow = TextOverflow.Ellipsis,
                  maxLines = 1,
                )
              }
            }
          }
        }
        OutlineOverlay(shape, color = if (enabled) colors.outline else colors.contentMuted)
      }
    }
  }
}

private class SegmentedControlEnabledProvider : PreviewParameterProvider<Boolean> {
  override val values = sequenceOf(true, false)
}

@Preview
@Composable
private fun SegmentedControlPreview(
  @PreviewParameter(SegmentedControlEnabledProvider::class) enabled: Boolean,
) {
  Theme {
    val options = remember { listOf("SP", "LP", "EP") }
    var value by remember { mutableStateOf(options[1]) }
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      SegmentedControl(
        value = value,
        onValueChange = { value = it },
        options = options,
        enabled = enabled,
      ) { it }
    }
  }
}

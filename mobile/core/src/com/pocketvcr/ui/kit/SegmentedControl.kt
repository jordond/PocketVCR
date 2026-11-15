package com.pocketvcr.ui.kit

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.composeunstyled.TabList
import com.composeunstyled.UnstyledTab
import com.composeunstyled.UnstyledTabGroup
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.segment_members_only
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource

/**
 * Segments share the width equally, which is what lets the filled segment slide between them.
 *
 * A segment in [locked] keeps its place and width but is muted and cannot be selected: a tap on
 * it goes to [onLockedClick] and the selection stays where it was. [trailing] sits after a
 * segment's text, for the chip that marks a locked one where the segments are wide enough.
 */
@Composable
fun <T> SegmentedControl(
  value: T,
  onValueChange: (T) -> Unit,
  options: List<T>,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  locked: Set<T> = emptySet(),
  onLockedClick: (T) -> Unit = {},
  trailing: (@Composable (T) -> Unit)? = null,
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
    tabs = options.filterNot { it in locked },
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
              if (option in locked) {
                LockedSegment(
                  text = label(option),
                  onClick = { onLockedClick(option) },
                  trailing = trailing?.let { { it(option) } },
                  modifier = Modifier.weight(1f).fillMaxHeight(),
                )
              } else {
                UnstyledTab(
                  key = option,
                  modifier = Modifier.weight(1f).fillMaxHeight(),
                  enabled = enabled,
                  contentAlignment = Alignment.Center,
                ) {
                  SegmentText(
                    text = label(option),
                    color =
                      when {
                        !selected -> colors.content
                        enabled -> colors.onPrimary
                        else -> colors.surface
                      },
                    trailing = trailing?.let { { it(option) } },
                  )
                }
              }
            }
          }
        }
        OutlineOverlay(shape, color = if (enabled) colors.outline else colors.contentMuted)
      }
    }
  }
}

@Composable
private fun SegmentText(
  text: String,
  color: Color,
  trailing: (@Composable () -> Unit)?,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = text,
      modifier = Modifier.weight(1f, fill = false).padding(horizontal = Theme.spacing.xs),
      color = color,
      style = Theme.typography.buttonSmall,
      overflow = TextOverflow.Ellipsis,
      maxLines = 1,
    )
    trailing?.invoke()
  }
}

/** Not a tab, so the tab group never selects it. */
@Composable
private fun LockedSegment(
  text: String,
  onClick: () -> Unit,
  trailing: (@Composable () -> Unit)?,
  modifier: Modifier = Modifier,
) {
  val description = stringResource(Res.string.segment_members_only, text)
  Box(
    modifier = modifier.clickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Box(Modifier.clearAndSetSemantics { contentDescription = description }) {
      SegmentText(text = text, color = Theme.colors.contentMuted, trailing = trailing)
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

@Preview
@Composable
private fun SegmentedControlLockedPreview() {
  Theme {
    val options = remember { listOf("480p", "720p", "1080p") }
    var value by remember { mutableStateOf(options[1]) }
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      SegmentedControl(
        value = value,
        onValueChange = { value = it },
        options = options,
        locked = setOf("1080p"),
        trailing = { Icon(Icons.Card, size = Theme.sizes.iconSmall) },
      ) { it }
    }
  }
}

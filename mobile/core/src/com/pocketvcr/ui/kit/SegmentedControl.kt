package com.pocketvcr.ui.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.composeunstyled.TabList
import com.composeunstyled.UnstyledTab
import com.composeunstyled.UnstyledTabGroup
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.segment_members_only
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.offsetShadow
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
  Segments(
    value = value,
    onValueChange = onValueChange,
    options = options,
    modifier = modifier,
    enabled = enabled,
    locked = locked,
    onLockedClick = onLockedClick,
    elevation = 0.dp,
    label = label,
    describesTabs = false,
    trailing = trailing,
  ) { option, color, tail ->
    SegmentText(text = label(option), color = color, trailing = tail)
  }
}

/**
 * A segmented control whose segments are each an [icon], announced by its [description]. It
 * stands on a shadow of [elevation]. Give it its width with [modifier]; the segments share it.
 */
@Composable
fun <T> SegmentedControl(
  value: T,
  onValueChange: (T) -> Unit,
  options: List<T>,
  icon: (T) -> ImageVector,
  description: @Composable (T) -> String,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  elevation: Dp = 0.dp,
) {
  Segments(
    value = value,
    onValueChange = onValueChange,
    options = options,
    modifier = modifier,
    enabled = enabled,
    locked = emptySet(),
    onLockedClick = {},
    elevation = elevation,
    label = description,
    describesTabs = true,
    trailing = null,
  ) { option, color, _ ->
    Icon(icon = icon(option), tint = color)
  }
}

@Composable
private fun <T> Segments(
  value: T,
  onValueChange: (T) -> Unit,
  options: List<T>,
  modifier: Modifier,
  enabled: Boolean,
  locked: Set<T>,
  onLockedClick: (T) -> Unit,
  elevation: Dp,
  label: @Composable (T) -> String,
  describesTabs: Boolean,
  trailing: (@Composable (T) -> Unit)?,
  segment: @Composable (option: T, color: Color, trailing: (@Composable () -> Unit)?) -> Unit,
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
    modifier = if (elevation > 0.dp) modifier.offsetShadow(elevation, shape, colors.shadow) else modifier,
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
                  modifier = Modifier.weight(1f).fillMaxHeight(),
                ) { segment(option, colors.contentMuted, trailing?.let { { it(option) } }) }
              } else {
                val said = if (describesTabs) label(option) else null
                UnstyledTab(
                  key = option,
                  modifier =
                    Modifier
                      .weight(1f)
                      .fillMaxHeight()
                      .then(if (said != null) Modifier.semantics { contentDescription = said } else Modifier),
                  enabled = enabled,
                  contentAlignment = Alignment.Center,
                ) {
                  // The colour follows the fill as it slides under the segment, rather than snapping ahead of it.
                  val color by animateColorAsState(
                    targetValue =
                      when {
                        !selected -> colors.content
                        enabled -> colors.onPrimary
                        else -> colors.surface
                      },
                    animationSpec = tween(Motion.Base, easing = Motion.EaseOut),
                    label = "SegmentContent",
                  )
                  segment(option, color, trailing?.let { { it(option) } })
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

/** Not a tab, so the tab group never selects it. It is announced as [text], members only. */
@Composable
private fun LockedSegment(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Box(
    modifier = modifier.clickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    val description = stringResource(Res.string.segment_members_only, text)
    Box(Modifier.clearAndSetSemantics { contentDescription = description }) { content() }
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

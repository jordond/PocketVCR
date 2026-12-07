package com.pocketvcr.feature.export.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme

internal enum class PickKind {
  // One of a group, of which one is picked.
  Choice,

  // On or off by itself.
  Switch,

  // Filled for show: a tap does something else.
  Button,
}

/**
 * Draws one choice of a row of them as [glyph] over [label], filled while it is [picked]. [glyph] is handed the
 * colour to draw in. A [muted] cell is one that cannot be picked yet, and [said] replaces [label] for a screen reader.
 * [kind] says what a tap does, which is what a screen reader announces.
 */
@Composable
internal fun PickCell(
  label: String,
  picked: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  muted: Boolean = false,
  said: String? = null,
  kind: PickKind = PickKind.Choice,
  maxLines: Int = 1,
  glyph: @Composable (content: Color) -> Unit,
) {
  val colors = Theme.colors
  val cell = Theme.shapes.sm
  val fill by animateColorAsState(
    targetValue = if (picked) colors.primary else Color.Transparent,
    animationSpec = tween(Motion.Base, easing = Motion.EaseOut),
    label = "PickCellFill",
  )
  val content =
    when {
      picked -> colors.onPrimary
      muted -> colors.contentMuted
      else -> colors.content
    }
  Column(
    modifier =
      modifier
        .heightIn(min = Theme.sizes.shapeCell)
        .clip(cell)
        .background(fill)
        .border(Theme.borders.regular, colors.outline, cell)
        .then(
          when (kind) {
            PickKind.Choice -> Modifier.selectable(selected = picked, role = Role.RadioButton, onClick = onClick)
            PickKind.Switch -> Modifier.toggleable(value = picked, role = Role.Switch, onValueChange = { onClick() })
            PickKind.Button -> Modifier.clickable(role = Role.Button, onClick = onClick)
          },
        ).padding(horizontal = Theme.spacing.xxs, vertical = Theme.spacing.xs),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    glyph(content)
    Text(
      text = label,
      modifier = if (said != null) Modifier.semantics { contentDescription = said } else Modifier,
      color = content,
      style = Theme.typography.caption,
      textAlign = TextAlign.Center,
      overflow = TextOverflow.Ellipsis,
      maxLines = maxLines,
    )
  }
}

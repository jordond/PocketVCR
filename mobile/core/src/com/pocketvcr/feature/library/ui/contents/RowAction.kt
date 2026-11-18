package com.pocketvcr.feature.library.ui.contents

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme

/**
 * One action of a row, as a small outline pill with its word. It is [rowAction] high in a
 * target of at least [controlSmall]. A dead one keeps its word in the muted colour, so the reason
 * for it can be read on the row. [description] is what a screen reader says when it is not the word.
 */
@Composable
internal fun RowAction(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  enabled: Boolean = true,
  description: String? = null,
) {
  val colors = Theme.colors
  val tone = if (enabled) colors.outline else colors.contentMuted
  Box(
    modifier =
      modifier
        .defaultMinSize(minWidth = Theme.sizes.controlSmall, minHeight = Theme.sizes.controlSmall)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .semantics { if (description != null) contentDescription = description },
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier =
        Modifier
          .heightIn(min = Theme.sizes.rowAction)
          .border(Theme.borders.thin, tone, Theme.shapes.pill)
          .padding(horizontal = Theme.spacing.sm),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (icon != null) Icon(icon, tint = tone, size = Theme.spacing.sm)
      Text(text, color = tone, style = Theme.typography.buttonSmall, maxLines = 1)
    }
  }
}

@Preview
@Composable
private fun RowActionPreview() {
  Theme {
    Row(
      modifier = Modifier.padding(Theme.spacing.md),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
      RowAction("Trim", onClick = {})
      RowAction("Up", onClick = {}, icon = Icons.ArrowUp, description = "Move up")
      RowAction("Down", onClick = {}, icon = Icons.ArrowDown, enabled = false, description = "Move down")
      RowAction("Take off", onClick = {})
    }
  }
}

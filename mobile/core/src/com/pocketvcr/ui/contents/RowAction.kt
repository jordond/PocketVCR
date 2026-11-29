package com.pocketvcr.ui.contents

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
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

/**
 * Draws a dead action with its word muted, so the reason for it can be read on the row. [description] replaces the
 * word for a screen reader.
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

private class RowActionProvider : PreviewParameterProvider<Ground> {
  override val values = sequenceOf(Ground.Night, Ground.Aisle)
}

@Composable
private fun RowActionSamples() {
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

@Preview
@Composable
private fun RowActionPreview(
  @PreviewParameter(RowActionProvider::class) ground: Ground,
) {
  PreviewTheme(ground = ground, fillWindow = false) { RowActionSamples() }
}

@LargeTextPreview
@Composable
private fun RowActionLargeTextPreview() {
  PreviewTheme(ground = Ground.Night, fillWindow = false) { RowActionSamples() }
}

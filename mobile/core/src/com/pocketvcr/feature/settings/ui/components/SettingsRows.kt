package com.pocketvcr.feature.settings.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.pocketvcr.ui.components.BandedCard
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.Switch
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ActionRow(
  label: StringResource,
  onClick: () -> Unit,
  danger: Boolean = false,
  enabled: Boolean = true,
  note: StringResource? = null,
  picked: Boolean = false,
) {
  val labelColor =
    when {
      !enabled -> Theme.colors.contentMuted
      picked -> Theme.colors.onHighlight
      danger -> Theme.colors.danger
      else -> Theme.colors.content
    }
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .then(if (picked) Modifier.background(Theme.colors.highlight) else Modifier)
        .semantics { selected = picked }
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
      Text(
        label,
        color = labelColor,
        style = Theme.typography.bodyLarge,
      )
      if (note != null) Text(note, color = Theme.colors.contentMuted, style = Theme.typography.caption)
    }
    Icon(Icons.Chevron, tint = labelColor, size = Theme.sizes.iconSmall)
  }
}

@Composable
internal fun ValueRow(
  label: StringResource,
  value: String,
  onClick: (() -> Unit)? = null,
) {
  ValueRow(label, onClick) {
    Text(value, color = Theme.colors.contentMuted, style = Theme.typography.body)
  }
}

/** A row that shows a value at its end, and a chevron after it where the row leads somewhere. */
@Composable
internal fun ValueRow(
  label: StringResource,
  onClick: (() -> Unit)? = null,
  value: @Composable () -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
        .padding(Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, modifier = Modifier.weight(1f), style = Theme.typography.bodyLarge)
    value()
    if (onClick != null) Icon(Icons.Chevron, size = Theme.sizes.iconSmall)
  }
}

/** A group of settings as a [BandedCard]. */
@Composable
internal fun Group(
  heading: StringResource,
  color: SleeveColor,
  icon: ImageVector? = null,
  rows: @Composable ColumnScope.() -> Unit,
) {
  BandedCard(stringResource(heading), color, icon = icon, content = rows)
}

@Composable
internal fun SwitchRow(
  label: StringResource,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  note: StringResource? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
      Text(label, style = Theme.typography.bodyLarge)
      if (note != null) Text(note, color = Theme.colors.contentMuted, style = Theme.typography.caption)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      contentDescription = stringResource(label),
    )
  }
}

/** A row whose control is too wide to sit beside its label. */
@Composable
internal fun StackedRow(
  label: StringResource,
  control: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(Theme.spacing.md),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    Text(label, style = Theme.typography.bodyLarge)
    control()
  }
}

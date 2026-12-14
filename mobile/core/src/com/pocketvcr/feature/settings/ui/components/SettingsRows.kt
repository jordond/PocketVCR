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
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.input.Switch
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.settings_auto_rewind
import com.pocketvcr.resources.settings_auto_rewind_note
import com.pocketvcr.resources.settings_clear_shelf
import com.pocketvcr.resources.settings_clear_shelf_running
import com.pocketvcr.resources.settings_deck
import com.pocketvcr.resources.settings_deck_sounds
import com.pocketvcr.resources.settings_group_deck
import com.pocketvcr.resources.settings_licences
import com.pocketvcr.resources.settings_support_id
import com.pocketvcr.resources.settings_version
import com.pocketvcr.ui.print.BandedCard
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
  modifier: Modifier = Modifier,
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
      modifier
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
  modifier: Modifier = Modifier,
) {
  ValueRow(label, onClick, modifier) {
    Text(value, color = Theme.colors.contentMuted, style = Theme.typography.body)
  }
}

@Composable
internal fun ValueRow(
  label: StringResource,
  onClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
  value: @Composable () -> Unit,
) {
  Row(
    modifier =
      modifier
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

/**
 * Puts [trailing] at the end of the band, as a short note on the whole group.
 */
@Composable
internal fun SettingsGroup(
  heading: StringResource,
  color: SleeveColor,
  icon: ImageVector? = null,
  modifier: Modifier = Modifier,
  trailing: String? = null,
  rows: @Composable ColumnScope.() -> Unit,
) {
  BandedCard(stringResource(heading), color, modifier = modifier, icon = icon, trailing = trailing, content = rows)
}

@Composable
internal fun SwitchRow(
  label: StringResource,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  note: StringResource? = null,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().padding(Theme.spacing.md),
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

@Composable
internal fun StackedRow(
  label: StringResource,
  modifier: Modifier = Modifier,
  control: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(Theme.spacing.md),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    Text(label, style = Theme.typography.bodyLarge)
    control()
  }
}

@Composable
private fun EveryRow() {
  PreviewTheme(Ground.Counter, fillWindow = false) {
    SettingsGroup(Res.string.settings_group_deck, SleeveColor.Magenta) {
      ActionRow(Res.string.settings_licences, onClick = {})
      ActionRow(Res.string.settings_licences, onClick = {}, picked = true)
      ActionRow(
        Res.string.settings_clear_shelf,
        onClick = {},
        danger = true,
        enabled = false,
        note = Res.string.settings_clear_shelf_running,
      )
      ValueRow(Res.string.settings_deck, value = "Rec Room", onClick = {})
      ValueRow(Res.string.settings_version, value = "1.0.0")
      SwitchRow(Res.string.settings_deck_sounds, checked = true, onCheckedChange = {})
      SwitchRow(Res.string.settings_auto_rewind, checked = false, onCheckedChange = {
      }, note = Res.string.settings_auto_rewind_note)
      StackedRow(Res.string.settings_support_id) { Text("\$RCAnonymousID:7f3c2a91d05e4b6c8a1f9e2d3b4c5a6f") }
    }
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun SettingsGroupPreview() {
  EveryRow()
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun SettingsGroupSmallPreview() {
  EveryRow()
}

@LargeTextPreview
@Composable
private fun SettingsGroupLargeTextPreview() {
  EveryRow()
}

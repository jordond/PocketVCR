package com.pocketvcr.feature.export.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.input.Switch
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.export.ui.ExportChoices
import com.pocketvcr.feature.export.ui.TextChoice
import com.pocketvcr.feature.export.ui.previewChoices
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_leader
import com.pocketvcr.resources.export_leader_note
import com.pocketvcr.resources.export_quality
import com.pocketvcr.resources.export_quality_4k
import com.pocketvcr.resources.export_quality_high
import com.pocketvcr.resources.export_quality_low
import com.pocketvcr.resources.export_quality_medium
import com.pocketvcr.resources.export_size
import com.pocketvcr.resources.export_size_gigabytes
import com.pocketvcr.resources.export_size_megabytes
import com.pocketvcr.resources.export_size_unknown
import com.pocketvcr.resources.export_text
import com.pocketvcr.resources.export_text_date
import com.pocketvcr.resources.export_text_none
import com.pocketvcr.resources.export_text_own
import com.pocketvcr.resources.export_text_play
import com.pocketvcr.resources.picture_shape
import com.pocketvcr.ui.copy.label
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val BytesPerMegabyte = 1_000_000L
private const val MegabytesPerGigabyte = 1_000L
private const val TenthsPerWhole = 10L

/**
 * Names 2160 the way a phone's camera does. The other qualities are named in plain words, as the copy's size in
 * pixels is under the preview.
 */
@Composable
internal fun ExportQuality.label(): String =
  stringResource(
    when (this) {
      ExportQuality.P480 -> Res.string.export_quality_low
      ExportQuality.P720 -> Res.string.export_quality_medium
      ExportQuality.P1080 -> Res.string.export_quality_high
      ExportQuality.P2160 -> Res.string.export_quality_4k
    },
  )

@Composable
internal fun ChoiceRows(
  choices: ExportChoices,
  modifier: Modifier = Modifier,
) {
  Column(modifier) {
    OptionRow(Res.string.picture_shape) { Text(stringResource(choices.shape.label)) }
    OptionRow(Res.string.export_quality) {
      Text(choices.quality.label())
    }
    OptionRow(Res.string.export_text) { Text(stringResource(choices.text.label())) }
    OptionRow(Res.string.export_size) { Text(sizeText(choices.bytes)) }
  }
}

@Composable
internal fun ChoiceChips(
  choices: ExportChoices,
  modifier: Modifier = Modifier,
  centred: Boolean = false,
) {
  FlowRow(
    modifier = modifier,
    horizontalArrangement =
      Arrangement.spacedBy(Theme.spacing.xs, if (centred) Alignment.CenterHorizontally else Alignment.Start),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    Chip(stringResource(choices.shape.label))
    Chip(choices.quality.label())
    Chip(stringResource(choices.text.label()))
    choices.bytes?.let { Chip(sizeText(it)) }
  }
}

@Composable
private fun Chip(text: String) {
  Tag(text = text, color = Color.Transparent, style = Theme.typography.caption)
}

internal fun TextChoice.label(): StringResource =
  when (this) {
    TextChoice.Off -> Res.string.export_text_none
    TextChoice.PlayAndCounter -> Res.string.export_text_play
    TextChoice.DateStamp -> Res.string.export_text_date
    TextChoice.Own -> Res.string.export_text_own
  }

@Composable
internal fun ChoiceLine(
  label: StringResource,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    Text(label, color = Theme.colors.primaryText, style = Theme.typography.label)
    content()
  }
}

@Composable
internal fun OptionRow(
  label: StringResource,
  onClick: (() -> Unit)? = null,
  value: @Composable () -> Unit,
) {
  Separator(color = Theme.colors.surface)
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
        .padding(vertical = Theme.spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
  ) {
    Text(label, modifier = Modifier.weight(1f), style = Theme.typography.label)
    Column(horizontalAlignment = Alignment.End) { value() }
  }
}

/**
 * Turns the tape leader on or off for this copy and the next.
 */
@Composable
internal fun LeaderRow(
  on: Boolean,
  onChange: (Boolean) -> Unit,
) {
  Separator(color = Theme.colors.surface)
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
      Text(Res.string.export_leader, style = Theme.typography.label)
      Text(Res.string.export_leader_note, color = Theme.colors.contentMuted, style = Theme.typography.caption)
    }
    Switch(checked = on, onCheckedChange = onChange, contentDescription = stringResource(Res.string.export_leader))
  }
}

@Composable
internal fun sizeText(bytes: Long?): String {
  if (bytes == null) return stringResource(Res.string.export_size_unknown)
  // To the nearest, so a 2.9 MB copy reads 3 MB and not 2.
  val megabytes = ((bytes + BytesPerMegabyte / 2) / BytesPerMegabyte).coerceAtLeast(1L)
  if (megabytes < MegabytesPerGigabyte) return stringResource(Res.string.export_size_megabytes, megabytes.toInt())
  val tenths = megabytes * TenthsPerWhole / MegabytesPerGigabyte
  return stringResource(
    Res.string.export_size_gigabytes,
    (tenths / TenthsPerWhole).toInt(),
    (tenths % TenthsPerWhole).toInt(),
  )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ChoiceRowsPreview() {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    ChoiceRows(previewChoices())
  }
}

@LargeTextPreview
@Composable
private fun ChoiceRowsLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    ChoiceRows(previewChoices(), Modifier.padding(Theme.spacing.md))
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ChoiceChipsPreview() {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    ChoiceChips(previewChoices())
  }
}

@LargeTextPreview
@Composable
private fun ChoiceChipsLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    ChoiceChips(previewChoices(), Modifier.padding(Theme.spacing.md))
  }
}

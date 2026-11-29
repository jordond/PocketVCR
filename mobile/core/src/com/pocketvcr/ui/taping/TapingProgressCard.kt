package com.pocketvcr.ui.taping

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.feedback.ProgressBar
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.taping_cancel
import com.pocketvcr.resources.taping_count
import com.pocketvcr.resources.taping_keep_browsing
import com.pocketvcr.resources.taping_left_off
import com.pocketvcr.resources.taping_line_cloud
import com.pocketvcr.resources.taping_line_copy
import com.pocketvcr.resources.taping_line_long
import com.pocketvcr.resources.taping_on_tape
import com.pocketvcr.resources.taping_progress_description
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Leaves the tape as it was on Cancel. Keep browsing shelves the tape and lets the work go on.
 */
@Composable
internal fun TapingProgressCard(
  count: TapingCount,
  onCancel: () -> Unit,
  onKeepBrowsing: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val position = stringResource(Res.string.taping_count, count.position, count.of)
  Surface(
    modifier =
      modifier
        .widthIn(
          max = Theme.sizes.tapingCard,
        ).padding(end = Theme.elevation.md, bottom = Theme.elevation.md),
    shape = Theme.shapes.xs,
    elevation = Theme.elevation.md,
  ) {
    Column(
      modifier = Modifier.padding(Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(position, style = Theme.typography.title)
        Text(
          stringResource(Res.string.taping_on_tape, count.onTape),
          modifier = Modifier.weight(1f),
          color = Theme.colors.contentMuted,
          style = Theme.typography.caption,
          textAlign = TextAlign.End,
        )
      }
      ProgressBar(
        progress = count.fraction,
        contentDescription = stringResource(Res.string.taping_progress_description, position),
      )
      Column(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
      ) {
        Text(lineFor(count), style = Theme.typography.label)
        if (count.leftOff > 0) {
          Text(
            pluralStringResource(Res.plurals.taping_left_off, count.leftOff, count.leftOff),
            color = Theme.colors.danger,
            style = Theme.typography.label,
          )
        }
        if (count.step == TapingStep.Downloading) {
          Text(
            stringResource(Res.string.taping_line_long),
            color = Theme.colors.contentMuted,
            style = Theme.typography.caption,
          )
        }
      }
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        itemVerticalAlignment = Alignment.CenterVertically,
      ) {
        Button(
          text = Res.string.taping_cancel,
          onClick = onCancel,
          variant = ButtonVariant.Outline,
          size = ButtonSize.Small,
        )
        Button(
          text = Res.string.taping_keep_browsing,
          onClick = onKeepBrowsing,
          variant = if (count.step == TapingStep.Downloading) ButtonVariant.Highlight else ButtonVariant.Primary,
          size = ButtonSize.Small,
        )
      }
    }
  }
}

@Composable
private fun lineFor(count: TapingCount): String =
  when (count.step) {
    TapingStep.Downloading -> stringResource(Res.string.taping_line_cloud, count.position)
    TapingStep.Copying, TapingStep.Waiting -> stringResource(Res.string.taping_line_copy)
  }

private class TapingProgressCardProvider : PreviewParameterProvider<TapingCount> {
  override val values =
    sequenceOf(
      TapingCount(3, 5, 2, 5, 0.5f, TapingStep.Copying, 0),
      TapingCount(3, 5, 2, 5, 0.45f, TapingStep.Downloading, 0),
      TapingCount(3, 4, 2, 4, 0.55f, TapingStep.Copying, 1),
      TapingCount(1, 2, 4, 6, 0.3f, TapingStep.Copying, 0),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TapingProgressCardPreview(
  @PreviewParameter(TapingProgressCardProvider::class) count: TapingCount,
) {
  PreviewTheme(fillWindow = false) {
    TapingProgressCard(count, onCancel = {}, onKeepBrowsing = {})
  }
}

@LargeTextPreview
@Composable
private fun TapingProgressCardLargeTextPreview() {
  PreviewTheme(fillWindow = false) {
    TapingProgressCard(
      TapingCount(3, 4, 2, 4, 0.55f, TapingStep.Copying, 1),
      onCancel = {},
      onKeepBrowsing = {},
    )
  }
}

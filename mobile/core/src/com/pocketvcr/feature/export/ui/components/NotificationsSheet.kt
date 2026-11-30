package com.pocketvcr.feature.export.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.overlay.Sheet
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_notifications_allow
import com.pocketvcr.resources.export_notifications_body
import com.pocketvcr.resources.export_notifications_skip
import com.pocketvcr.resources.export_notifications_title

/**
 * Says what the system's notification prompt is for, before the first copy shows it. [onDismiss] puts the sheet away
 * without starting the copy.
 */
@Composable
internal fun NotificationsSheet(
  visible: Boolean,
  onAllow: () -> Unit,
  onSkip: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Sheet(visible = visible, onDismiss = onDismiss, modifier = modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
      Text(Res.string.export_notifications_title, style = Theme.typography.title)
      Text(Res.string.export_notifications_body, style = Theme.typography.bodyLarge)
      Button(
        text = Res.string.export_notifications_allow,
        onClick = onAllow,
        modifier = Modifier.padding(top = Theme.spacing.xs, end = Theme.elevation.sm).fillMaxWidth(),
      )
      Button(
        text = Res.string.export_notifications_skip,
        onClick = onSkip,
        modifier = Modifier.align(Alignment.CenterHorizontally),
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
      )
    }
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun NotificationsSheetPreview() {
  PreviewTheme { NotificationsSheet(visible = true, onAllow = {}, onSkip = {}, onDismiss = {}) }
}

@LargeTextPreview
@Composable
private fun NotificationsSheetLargeTextPreview() {
  PreviewTheme { NotificationsSheet(visible = true, onAllow = {}, onSkip = {}, onDismiss = {}) }
}

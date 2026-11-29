package com.pocketvcr.feature.settings.ui.licences.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.licences.Licence
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.settings.ui.licences.previewLicences

@Composable
internal fun LicenceRow(
  licence: Licence,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = Theme.sizes.touchTarget)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(Theme.spacing.md),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs, Alignment.CenterVertically),
  ) {
    Text(licence.name, style = Theme.typography.bodyLarge)
    Text(licence.licenceName, color = Theme.colors.contentMuted, style = Theme.typography.caption)
  }
}

private class LicenceRowProvider : PreviewParameterProvider<Licence> {
  override val values = previewLicences().asSequence()
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun LicenceRowPreview(
  @PreviewParameter(LicenceRowProvider::class) licence: Licence,
) {
  PreviewTheme(fillWindow = false) { LicenceRow(licence = licence, onClick = {}) }
}

@LargeTextPreview
@Composable
private fun LicenceRowLargeTextPreview() {
  PreviewTheme(fillWindow = false) { LicenceRow(licence = previewLicences().last(), onClick = {}) }
}

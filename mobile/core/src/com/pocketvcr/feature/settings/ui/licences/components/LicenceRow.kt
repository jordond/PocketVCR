package com.pocketvcr.feature.settings.ui.licences.components

import androidx.compose.foundation.background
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
import com.pocketvcr.core.domain.licences.Licence
import com.pocketvcr.core.domain.licences.LicenceId
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme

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

@Preview
@Composable
private fun LicenceRowPreview() {
  Theme {
    LicenceRow(
      licence = Licence(LicenceId("compose"), "Compose Multiplatform", "Apache License 2.0"),
      onClick = {},
      modifier = Modifier.background(Theme.colors.ground),
    )
  }
}

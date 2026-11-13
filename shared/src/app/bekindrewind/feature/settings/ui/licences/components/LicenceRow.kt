package app.bekindrewind.feature.settings.ui.licences.components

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
import app.bekindrewind.core.domain.licences.Licence
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.theme.Theme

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

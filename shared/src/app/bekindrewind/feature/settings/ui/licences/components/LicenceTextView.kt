package app.bekindrewind.feature.settings.ui.licences.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.licences_unreadable
import app.bekindrewind.ui.kit.Surface
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.theme.Theme

@Composable
private fun LicenceHeading(
  name: String,
  licenceName: String,
  modifier: Modifier = Modifier,
) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Text(name, style = Theme.typography.title)
    Text(licenceName, color = Theme.colors.contentMuted, style = Theme.typography.label)
  }
}

/** Each paragraph is its own lazy item, so that a long text lays out only what is on screen. */
@Composable
internal fun LicenceTextView(
  name: String,
  licenceName: String,
  paragraphs: List<String>,
  modifier: Modifier = Modifier,
) {
  Surface(modifier.fillMaxSize()) {
    LazyColumn(
      contentPadding = PaddingValues(Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
      item { LicenceHeading(name, licenceName) }
      items(paragraphs) { paragraph -> Text(paragraph, style = Theme.typography.body) }
    }
  }
}

@Composable
internal fun LicenceUnreadable(
  name: String,
  licenceName: String,
  modifier: Modifier = Modifier,
) {
  Column(modifier.padding(Theme.spacing.md), verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    LicenceHeading(name, licenceName)
    Text(Res.string.licences_unreadable, color = Theme.colors.contentMuted, style = Theme.typography.bodyLarge)
  }
}

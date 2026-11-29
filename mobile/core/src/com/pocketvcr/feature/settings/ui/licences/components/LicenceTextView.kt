package com.pocketvcr.feature.settings.ui.licences.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.settings.ui.licences.previewLicenceParagraphs
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.licences_unreadable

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

@Composable
internal fun LicenceTextView(
  name: String,
  licenceName: String,
  paragraphs: List<String>,
  modifier: Modifier = Modifier,
) {
  Surface(modifier.fillMaxSize(), elevation = Theme.elevation.md) {
    // Each paragraph is its own lazy item, so a long text lays out only what is on screen.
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

@Composable
private fun ComposeLicenceText() {
  PreviewTheme {
    LicenceTextView(
      name = "Compose Multiplatform",
      licenceName = "Apache License 2.0",
      paragraphs = previewLicenceParagraphs(),
      modifier = Modifier.padding(Theme.spacing.md),
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun LicenceTextViewPreview() {
  ComposeLicenceText()
}

@LargeTextPreview
@Composable
private fun LicenceTextViewLargeTextPreview() {
  ComposeLicenceText()
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun LicenceUnreadablePreview() {
  PreviewTheme(fillWindow = false) {
    LicenceUnreadable(name = "Space Grotesk", licenceName = "SIL Open Font License 1.1")
  }
}

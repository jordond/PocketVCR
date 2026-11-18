package com.pocketvcr.feature.settings.ui.licences.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.licences_unreadable
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme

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
  Surface(modifier.fillMaxSize(), elevation = Theme.elevation.md) {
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

@Preview
@Composable
private fun LicenceTextViewPreview() {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md).height(320.dp)) {
      LicenceTextView(
        name = "Compose Multiplatform",
        licenceName = "Apache License 2.0",
        paragraphs =
          listOf(
            "Apache License\nVersion 2.0, January 2004",
            "Licensed under the Apache License, Version 2.0 (the \"License\"); you may not use this file except " +
              "in compliance with the License.",
          ),
      )
    }
  }
}

@Preview
@Composable
private fun LicenceUnreadablePreview() {
  Theme {
    LicenceUnreadable(
      name = "Space Grotesk",
      licenceName = "SIL Open Font License 1.1",
      modifier = Modifier.background(Theme.colors.ground),
    )
  }
}

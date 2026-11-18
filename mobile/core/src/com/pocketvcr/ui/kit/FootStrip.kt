package com.pocketvcr.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalContentColor
import com.pocketvcr.ui.theme.Theme

/**
 * The band fixed at the foot of a screen that holds its main action, such as "Add a video". It is
 * in the ground's `footStrip` colour, which stands apart from the ground, with a `borders.regular`
 * line in `outline` along its top. It reaches down under the bottom system bar and keeps its
 * [content] clear of it; the content brings its own padding.
 */
@Composable
fun FootStrip(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  Column(modifier.fillMaxWidth().background(Theme.colors.footStrip)) {
    Separator(thickness = Theme.borders.regular)
    CompositionLocalProvider(LocalContentColor provides Theme.colors.onFootStrip) {
      Box(Modifier.fillMaxWidth().safePadding(WindowInsetsSides.Bottom), content = content)
    }
  }
}

@Preview(widthDp = 390)
@Composable
private fun FootStripPreview() {
  Theme(Ground.Aisle) {
    Box(Modifier.background(Theme.colors.ground).padding(top = Theme.spacing.xl)) {
      FootStrip {
        Button(
          onClick = {},
          modifier = Modifier.padding(Theme.spacing.md),
          size = ButtonSize.Large,
          fullWidth = true,
        ) {
          Text("Add a video")
        }
      }
    }
  }
}

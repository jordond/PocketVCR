package com.pocketvcr.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme

/**
 * The shop's counter, at the foot of a page that sells: a [FootStrip] with a white lip
 * along its top, between two rules. Like the strip it reaches down under the bottom system bar and
 * keeps its [content] clear of it, and the content brings its own padding.
 */
@Composable
fun CounterFoot(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  Column(modifier.fillMaxWidth()) {
    Separator(thickness = Theme.borders.regular)
    Box(Modifier.fillMaxWidth().height(Theme.sizes.counterLip).background(Theme.colors.surface))
    // The strip's own rule is the lip's lower one.
    FootStrip(content = content)
  }
}

@Preview(widthDp = 390)
@Composable
private fun CounterFootPreview() {
  Theme(Ground.Till) {
    Box(Modifier.background(Theme.colors.ground).padding(top = Theme.spacing.xl)) {
      CounterFoot {
        Button(
          onClick = {},
          modifier = Modifier.padding(Theme.spacing.md),
          size = ButtonSize.Large,
          fullWidth = true,
        ) {
          Text("Buy this pack · USD 1.99")
        }
      }
    }
  }
}

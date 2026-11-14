package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_tag
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource

private const val PercentOfFraction = 100

/** Shows an export that is running, and leads back to it when tapped. */
@Composable
fun ExportTag(
  fraction: Float,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val percent = (fraction.coerceIn(0f, 1f) * PercentOfFraction).toInt()
  Box(
    modifier = modifier.heightIn(min = Theme.sizes.touchTarget).clickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Tag(text = stringResource(Res.string.export_tag, percent))
  }
}

private class ExportFractionProvider : PreviewParameterProvider<Float> {
  override val values = sequenceOf(0f, 0.42f, 1f)
}

@Preview
@Composable
private fun ExportTagPreview(
  @PreviewParameter(ExportFractionProvider::class) fraction: Float,
) {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      ExportTag(fraction = fraction, onClick = {})
    }
  }
}

package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_tag
import org.jetbrains.compose.resources.stringResource

private const val PercentOfFraction = 100

@Composable
internal fun ExportTag(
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

private class PreviewExportTag(
  val fraction: Float,
  val ground: Ground = Ground.Aisle,
)

private class ExportTagProvider : PreviewParameterProvider<PreviewExportTag> {
  override val values =
    sequenceOf(
      PreviewExportTag(0f),
      PreviewExportTag(0.42f),
      PreviewExportTag(1f),
      PreviewExportTag(0.42f, Ground.Night),
    )
}

@Preview
@Composable
private fun ExportTagPreview(
  @PreviewParameter(ExportTagProvider::class) tag: PreviewExportTag,
) {
  PreviewTheme(ground = tag.ground, fillWindow = false) {
    ExportTag(fraction = tag.fraction, onClick = {})
  }
}

@LargeTextPreview
@Composable
private fun ExportTagLargeTextPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    ExportTag(fraction = 0.42f, onClick = {})
  }
}

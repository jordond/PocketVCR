package com.pocketvcr.feature.library.ui.label.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.label.LabelMakerAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.label_picture
import com.pocketvcr.resources.label_picture_old
import com.pocketvcr.resources.label_use_first_picture
import com.pocketvcr.ui.sleeve.PictureThumb
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

/**
 * Makes the picture again only on request.
 */
@Composable
internal fun LabelPictureRow(
  picture: ImageBitmap?,
  outdated: Boolean,
  remaking: Boolean,
  dispatcher: Dispatcher<LabelMakerAction>,
  modifier: Modifier = Modifier,
) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Text(Res.string.label_picture, style = Theme.typography.caption)
    Row(
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      PictureThumb(picture)
      if (outdated) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
          Button(
            text = Res.string.label_use_first_picture,
            onClick = dispatcher.rememberRelay(LabelMakerAction.UseFirstPicture),
            modifier = Modifier.fillMaxWidth(),
            variant = ButtonVariant.Outline,
            enabled = !remaking,
          )
          Text(
            stringResource(Res.string.label_picture_old),
            color = Theme.colors.contentMuted,
            style = Theme.typography.caption,
          )
        }
      }
    }
  }
}

private class PreviewLabelPictureRow(
  val outdated: Boolean,
  val remaking: Boolean = false,
)

private class LabelPictureRowProvider : PreviewParameterProvider<PreviewLabelPictureRow> {
  override val values =
    sequenceOf(
      PreviewLabelPictureRow(outdated = false),
      PreviewLabelPictureRow(outdated = true),
      PreviewLabelPictureRow(outdated = true, remaking = true),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun LabelPictureRowPreview(
  @PreviewParameter(LabelPictureRowProvider::class) row: PreviewLabelPictureRow,
) {
  PreviewTheme(ground = Ground.Night, fillWindow = false) {
    LabelPictureRow(
      picture = null,
      outdated = row.outdated,
      remaking = row.remaking,
      dispatcher = {},
    )
  }
}

@LargeTextPreview
@Composable
private fun LabelPictureRowLargeTextPreview() {
  PreviewTheme(ground = Ground.Night, fillWindow = false) {
    LabelPictureRow(
      picture = null,
      outdated = true,
      remaking = false,
      dispatcher = {},
    )
  }
}

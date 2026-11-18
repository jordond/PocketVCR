package com.pocketvcr.feature.library.ui.label

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.label_picture
import com.pocketvcr.resources.label_picture_old
import com.pocketvcr.resources.label_use_first_picture
import com.pocketvcr.ui.components.PictureThumb
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

/**
 * The picture on the label, and while it is of a video that is no longer first, the way to take
 * it again. The picture is only made again on request.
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

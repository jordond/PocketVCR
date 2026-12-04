package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.RoundButton
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.contents.PictureCut
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_osd_trim
import com.pocketvcr.resources.contents_play_here
import com.pocketvcr.resources.contents_preview
import com.pocketvcr.resources.contents_trim_preview
import com.pocketvcr.resources.osd_pause
import com.pocketvcr.ui.copy.clock
import com.pocketvcr.ui.hardware.television.OsdOverlay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val PreviewRatio = 3f / 2f

/**
 * Shows the tape paused at the playhead: the picture of the video that plays there, with the time on the tape.
 * The picture is cut to [shape] (width over height) or, with none, to its own shape, as close as [cut] says, as
 * it plays. [onPlay] is null when no video plays there, and the button goes dead. While [trimming], the picture is
 * the video's at the end being held and [at] is the time in that video.
 */
@Composable
internal fun ContentsPreview(
  picture: ImageBitmap?,
  at: Duration,
  onPlay: (() -> Unit)?,
  modifier: Modifier = Modifier,
  shape: Float? = null,
  cut: PictureCut = PictureCut(),
  trimming: Boolean = false,
) {
  val time = at.clock()
  val description =
    stringResource(if (trimming) Res.string.contents_trim_preview else Res.string.contents_preview, time)
  // The button hangs below the picture by less than half its height, and the room is kept for it.
  val hang = Theme.sizes.controlLarge / 2 - Theme.spacing.xs
  Box(modifier.padding(bottom = hang)) {
    Surface(
      modifier = Modifier.fillMaxWidth().aspectRatio(PreviewRatio).semantics { contentDescription = description },
      color = Theme.colors.outline,
      elevation = Theme.elevation.md,
    ) {
      if (picture != null) {
        val shown = shape ?: (picture.width.toFloat() / picture.height)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Canvas(
            Modifier
              .aspectRatio(shown, matchHeightConstraintsFirst = shown < PreviewRatio)
              .clipToBounds(),
          ) { drawCut(picture, cut, shown) }
        }
      }
      OsdOverlay(
        modifier = Modifier.clearAndSetSemantics { },
        topLeft = stringResource(if (trimming) Res.string.contents_osd_trim else Res.string.osd_pause),
        topRight = time,
      )
    }
    RoundButton(
      icon = Icons.Play,
      contentDescription = stringResource(Res.string.contents_play_here),
      onClick = { onPlay?.invoke() },
      modifier = Modifier.align(Alignment.BottomEnd).offset(x = -Theme.spacing.sm, y = hang),
      fill = Theme.colors.highlight,
      size = Theme.sizes.controlLarge,
      iconSize = Theme.sizes.iconPlay,
      enabled = onPlay != null,
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ContentsPreviewPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    ContentsPreview(picture = null, at = 10.seconds, onPlay = {}, modifier = Modifier.padding(Theme.spacing.lg))
  }
}

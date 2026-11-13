package app.bekindrewind.feature.library.ui.grid.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.bekindrewind.core.domain.library.DeviceVideo
import app.bekindrewind.core.domain.library.DeviceVideoId
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.grid_description_separator
import app.bekindrewind.resources.grid_in_cloud
import app.bekindrewind.resources.grid_on_shelf
import app.bekindrewind.resources.grid_opening
import app.bekindrewind.ui.components.date
import app.bekindrewind.ui.components.tapeLength
import app.bekindrewind.ui.components.toTapeDate
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Icon
import app.bekindrewind.ui.kit.OutlineOverlay
import app.bekindrewind.ui.kit.Spinner
import app.bekindrewind.ui.kit.Tag
import app.bekindrewind.ui.theme.Theme
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

/** A square thumbnail. It asks for its picture when it is first composed, so only the cells on screen load one. */
@Composable
internal fun VideoCell(
  video: DeviceVideo,
  onShelf: Boolean,
  opening: Boolean,
  zone: TimeZone,
  thumbnailPx: Int,
  thumbnail: suspend (DeviceVideoId, Int) -> ImageBitmap?,
  inCloud: suspend (VideoRef) -> Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val picture by produceState<ImageBitmap?>(null, video.id, thumbnailPx) { value = thumbnail(video.id, thumbnailPx) }
  val cloud by produceState(false, video.id) { value = inCloud(video.video) }
  val shape = Theme.shapes.xs
  val length = video.duration.tapeLength()
  val shot = video.recordedAt?.toTapeDate(zone)?.date()
  val description =
    listOfNotNull(
      stringResource(Res.string.grid_on_shelf).takeIf { onShelf },
      stringResource(Res.string.grid_in_cloud).takeIf { cloud },
      length,
      shot,
    ).joinToString(stringResource(Res.string.grid_description_separator))
  Box(
    modifier =
      modifier
        .aspectRatio(1f)
        .clip(shape)
        .background(Theme.colors.surface)
        .clickable(role = Role.Button, onClick = onClick)
        .semantics(mergeDescendants = true) { contentDescription = description },
  ) {
    picture?.let {
      Image(bitmap = it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
    if (onShelf) {
      Tag(
        Res.string.grid_on_shelf,
        Modifier.align(Alignment.TopStart).padding(Theme.spacing.xxs).clearAndSetSemantics { },
      )
    }
    if (cloud) {
      val chip = Theme.shapes.xs
      Box(
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .padding(Theme.spacing.xxs)
            .background(Theme.colors.surface, chip)
            .border(Theme.borders.thin, Theme.colors.outline, chip)
            .padding(Theme.spacing.xxs)
            .clearAndSetSemantics { },
      ) {
        Icon(Icons.Cloud, size = Theme.sizes.iconSmall)
      }
    }
    Tag(
      text = length,
      modifier = Modifier.align(Alignment.BottomEnd).padding(Theme.spacing.xxs).clearAndSetSemantics { },
      color = Theme.colors.surface,
    )
    if (opening) {
      Box(Modifier.fillMaxSize().background(Theme.colors.scrim), contentAlignment = Alignment.Center) {
        Spinner(contentDescription = stringResource(Res.string.grid_opening))
      }
    }
    OutlineOverlay(shape, width = Theme.borders.thin)
  }
}

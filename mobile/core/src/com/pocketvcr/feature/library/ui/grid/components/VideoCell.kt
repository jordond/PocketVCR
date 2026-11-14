package com.pocketvcr.feature.library.ui.grid.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.pocketvcr.core.domain.library.DeviceVideo
import com.pocketvcr.core.domain.library.DeviceVideoId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.grid_description_separator
import com.pocketvcr.resources.grid_in_cloud
import com.pocketvcr.resources.grid_on_shelf
import com.pocketvcr.resources.grid_opening
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.tapeLength
import com.pocketvcr.ui.components.toTapeDate
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.OutlineOverlay
import com.pocketvcr.ui.kit.Spinner
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.theme.Theme
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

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
  val shot = remember(video.recordedAt, zone) { video.recordedAt?.toTapeDate(zone) }?.date()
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

private class PreviewCell(
  val onShelf: Boolean = false,
  val opening: Boolean = false,
  val inCloud: Boolean = false,
)

private class VideoCellProvider : PreviewParameterProvider<PreviewCell> {
  override val values =
    sequenceOf(
      PreviewCell(),
      PreviewCell(onShelf = true),
      PreviewCell(inCloud = true),
      PreviewCell(onShelf = true, inCloud = true),
      PreviewCell(opening = true),
    )
}

@Preview
@Composable
private fun VideoCellPreview(
  @PreviewParameter(VideoCellProvider::class) cell: PreviewCell,
) {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      VideoCell(
        video =
          DeviceVideo(
            id = DeviceVideoId("video"),
            video = VideoRef.Uri("content://video/1"),
            duration = 3.minutes,
            recordedAt = Instant.parse("1994-07-16T15:30:00Z"),
          ),
        onShelf = cell.onShelf,
        opening = cell.opening,
        zone = TimeZone.UTC,
        thumbnailPx = 0,
        thumbnail = { _, _ -> null },
        inCloud = { cell.inCloud },
        onClick = {},
        modifier = Modifier.width(120.dp),
      )
    }
  }
}

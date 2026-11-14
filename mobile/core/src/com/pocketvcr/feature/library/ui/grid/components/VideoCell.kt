package com.pocketvcr.feature.library.ui.grid.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.pocketvcr.core.domain.library.DeviceVideo
import com.pocketvcr.core.domain.library.DeviceVideoId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.feature.library.ui.grid.CellOrigin
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.grid_description_separator
import com.pocketvcr.resources.grid_in_cloud
import com.pocketvcr.resources.grid_on_shelf
import com.pocketvcr.ui.components.SleevePrint
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.moment
import com.pocketvcr.ui.components.tapeLength
import com.pocketvcr.ui.components.toTapeDate
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.OutlineOverlay
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.offsetShadow
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * A square thumbnail. It asks for its picture when it is first composed, so only the cells on screen load one.
 *
 * A tap reports where the cell is and what the video's sleeve will say, in [sleeveColor], so the
 * taping can lift the picture out of it. While the picture is [away] the cell is empty.
 */
@Composable
internal fun VideoCell(
  video: DeviceVideo,
  onShelf: Boolean,
  away: Boolean,
  sleeveColor: SleeveColor,
  zone: TimeZone,
  thumbnailPx: Int,
  thumbnail: suspend (DeviceVideoId, Int) -> ImageBitmap?,
  inCloud: suspend (VideoRef) -> Boolean,
  onClick: (CellOrigin?) -> Unit,
  modifier: Modifier = Modifier,
) {
  val picture by produceState<ImageBitmap?>(null, video.id, thumbnailPx) { value = thumbnail(video.id, thumbnailPx) }
  val cloud by produceState(false, video.id) { value = inCloud(video.video) }
  val shape = Theme.shapes.xs
  val length = video.duration.tapeLength()
  val shot = remember(video.recordedAt, zone) { video.recordedAt?.toTapeDate(zone) }?.date()
  // A tape with no recorded date is dated when it is added, which is now.
  val made = remember(video.recordedAt, zone) { (video.recordedAt ?: Clock.System.now()).toTapeDate(zone) }
  val print = SleevePrint(made.date(), made.moment(), length, sleeveColor, picture)
  val place = remember { CellPlace() }
  val description =
    listOfNotNull(
      stringResource(Res.string.grid_on_shelf).takeIf { onShelf },
      stringResource(Res.string.grid_in_cloud).takeIf { cloud },
      length,
      shot,
    ).joinToString(stringResource(Res.string.grid_description_separator))
  // The shadow and the On shelf tag draw outside the picture's clip, so the clip is on an inner box.
  Box(
    modifier =
      modifier
        .aspectRatio(1f)
        // A flat empty cell reads as "the picture has gone".
        .offsetShadow(if (away) Theme.elevation.none else Theme.elevation.sm, shape, Theme.colors.shadow)
        .clickable(role = Role.Button) { onClick(place.bounds()?.let { CellOrigin(it, print) }) }
        .semantics(mergeDescendants = true) { contentDescription = description },
  ) {
    // Placed here and not on the outer box, so the taping lifts the picture's own rectangle.
    Box(
      Modifier
        .fillMaxSize()
        .clip(shape)
        .background(Theme.colors.surface)
        .onPlaced { place.coordinates = it },
    ) {
      if (!away) CellPicture(picture, cloud, length)
      OutlineOverlay(shape)
    }
    if (onShelf && !away) {
      val overhang = Theme.sizes.gridTagOverhang
      Tag(
        Res.string.grid_on_shelf,
        Modifier.align(Alignment.TopStart).offset(x = -overhang, y = overhang).clearAndSetSemantics { },
        tiltDegrees = OnShelfTilt,
      )
    }
  }
}

@Composable
private fun BoxScope.CellPicture(
  picture: ImageBitmap?,
  cloud: Boolean,
  length: String,
) {
  picture?.let {
    Image(bitmap = it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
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
    style = Theme.typography.caption,
  )
}

private const val OnShelfTilt = -5f

/** Where a cell is laid out. Its bounds are worked out when it is tapped, so scrolling costs a cell nothing. */
private class CellPlace {
  var coordinates: LayoutCoordinates? = null

  /** The bounds are not clipped to the screen, so a cell that is partly scrolled away keeps its size. */
  fun bounds(): Rect? = coordinates?.takeIf { it.isAttached }?.let { Rect(it.positionInRoot(), it.size.toSize()) }
}

private class PreviewCell(
  val onShelf: Boolean = false,
  val away: Boolean = false,
  val inCloud: Boolean = false,
)

private class VideoCellProvider : PreviewParameterProvider<PreviewCell> {
  override val values =
    sequenceOf(
      PreviewCell(),
      PreviewCell(onShelf = true),
      PreviewCell(inCloud = true),
      PreviewCell(onShelf = true, inCloud = true),
      PreviewCell(away = true),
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
        away = cell.away,
        sleeveColor = SleeveColor.Magenta,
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

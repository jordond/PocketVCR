package com.pocketvcr.feature.library.ui.grid.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.library.DeviceVideo
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.foundation.OutlineOverlay
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.offsetShadow
import com.pocketvcr.feature.library.ui.grid.CellPlace
import com.pocketvcr.feature.library.ui.grid.LocalCellRegistry
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.grid_can_pick_description
import com.pocketvcr.resources.grid_cannot_pick_description
import com.pocketvcr.resources.grid_description_separator
import com.pocketvcr.resources.grid_in_cloud
import com.pocketvcr.resources.grid_on_shelf
import com.pocketvcr.resources.grid_on_this_tape
import com.pocketvcr.resources.grid_picked_description
import com.pocketvcr.resources.grid_start_several
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.moment
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.copy.toTapeDate
import com.pocketvcr.ui.sleeve.MissingPicture
import com.pocketvcr.ui.sleeve.OrderMark
import com.pocketvcr.ui.sleeve.OrderMarkKind
import com.pocketvcr.ui.sleeve.SleevePrint
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@Immutable
internal sealed interface CellSelection {
  data object Off : CellSelection

  data object Pickable : CellSelection

  data class Picked(
    val position: Int,
    val of: Int,
  ) : CellSelection

  data object Drained : CellSelection

  data object OnTape : CellSelection
}

@Composable
internal fun videoPrint(
  video: DeviceVideo,
  zone: TimeZone,
  sleeveColor: SleeveColor,
  picture: ImageBitmap?,
): SleevePrint {
  // A tape with no recorded date is dated when it is added, which is now.
  val made = remember(video.recordedAt, zone) { (video.recordedAt ?: Clock.System.now()).toTapeDate(zone) }
  return SleevePrint(made.date(), made.moment(), video.duration.tapeLength(), sleeveColor, picture)
}

/**
 * Asks for its picture when first composed, so only the cells on screen load one. A tap reports where
 * the cell is and what the video's sleeve will say, so the taping can lift the picture out of it.
 *
 * With [onStart], while the grid is not selecting, the cell shows an empty order mark: a tap on it, or the
 * cell's long-click action from a screen reader, starts selecting with this video picked. The grid handles
 * a held finger itself.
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
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  selection: CellSelection = CellSelection.Off,
  onStart: (() -> Unit)? = null,
) {
  val picture by produceState<ImageBitmap?>(null, video.id, thumbnailPx) { value = thumbnail(video.id, thumbnailPx) }
  val cloud by produceState(false, video.id) { value = inCloud(video.video) }
  val shape = Theme.shapes.xs
  val shot = remember(video.recordedAt, zone) { video.recordedAt?.toTapeDate(zone) }?.date()
  val print = videoPrint(video, zone, sleeveColor, picture)
  val length = print.duration
  val place = remember { CellPlace() }
  SideEffect { place.print = print }
  val registry = LocalCellRegistry.current
  DisposableEffect(registry, video.id, place) {
    registry.join(video.id, place)
    onDispose { registry.leave(video.id, place) }
  }
  val picked = selection as? CellSelection.Picked
  val reduced = LocalReducedMotion.current
  val sitDown = with(LocalDensity.current) { Theme.elevation.sm.toPx() }
  val seated by animateFloatAsState(if (picked != null) 1f else 0f, if (reduced) snap() else tween(Motion.Fast))
  val mark = remember { Animatable(1f) }
  val wasPicked = remember { mutableStateOf(picked != null) }
  // Only the video picked last has its mark pop. Another pick takes that from it, and it snaps to rest.
  val latest = picked != null && picked.position == picked.of
  LaunchedEffect(picked != null, latest) {
    val fresh = picked != null && !wasPicked.value
    wasPicked.value = picked != null
    if (fresh && latest && !reduced) {
      mark.snapTo(Motion.PopFrom)
      mark.animateTo(1f, Motion.Pop)
    } else {
      mark.snapTo(1f)
    }
  }
  val dimmed = selection == CellSelection.Drained || selection == CellSelection.OnTape
  val shelfTag = onShelf && selection != CellSelection.OnTape
  val starter = onStart.takeIf { selection == CellSelection.Off && !away }
  val startLabel = stringResource(Res.string.grid_start_several)
  val description =
    listOfNotNull(
      picked?.let { stringResource(Res.string.grid_picked_description, it.position, it.of) },
      stringResource(Res.string.grid_on_this_tape).takeIf { selection == CellSelection.OnTape },
      stringResource(Res.string.grid_cannot_pick_description).takeIf { selection == CellSelection.Drained },
      stringResource(Res.string.grid_can_pick_description).takeIf { selection == CellSelection.Pickable },
      stringResource(Res.string.grid_on_shelf).takeIf { shelfTag },
      stringResource(Res.string.grid_in_cloud).takeIf { cloud },
      length,
      shot,
    ).joinToString(stringResource(Res.string.grid_description_separator))
  // The shadow and the On shelf tag draw outside the picture's clip, so the clip is on an inner box.
  Box(
    modifier =
      modifier
        .aspectRatio(1f)
        // A picked cell sits down onto where its shadow was.
        .graphicsLayer {
          translationX = sitDown * seated
          translationY = sitDown * seated
        }
        // A flat empty cell reads as "the picture has gone".
        .offsetShadow(
          if (away || picked != null ||
            dimmed
          ) {
            Theme.elevation.none
          } else {
            Theme.elevation.sm
          },
          shape,
          Theme.colors.shadow,
        ).clickable(role = Role.Button, onClick = onClick)
        .semantics(mergeDescendants = true) {
          contentDescription = description
          if (starter != null) {
            onLongClick(startLabel) {
              starter()
              true
            }
          }
        },
  ) {
    // Here and not on the outer box, so the taping lifts the picture's own rectangle.
    Box(
      Modifier
        .fillMaxSize()
        .clip(shape)
        .background(Theme.colors.surface)
        .onPlaced { place.coordinates = it },
    ) {
      if (!away) CellPicture(picture, cloud, length, dimmed)
      if (picked != null) {
        Box(Modifier.fillMaxSize().border(Theme.sizes.pickedRing, Theme.colors.highlight))
      }
      OutlineOverlay(shape)
    }
    if ((shelfTag || selection == CellSelection.OnTape) && !away) {
      val overhang = Theme.sizes.gridTagOverhang
      Tag(
        if (selection == CellSelection.OnTape) Res.string.grid_on_this_tape else Res.string.grid_on_shelf,
        Modifier
          .align(Alignment.TopStart)
          .offset(
            x = -overhang,
            y =
              if (selection == CellSelection.Off &&
                starter == null
              ) {
                overhang
              } else {
                Theme.sizes.orderMark
              },
          ).clearAndSetSemantics { },
        tiltDegrees = OnShelfTilt,
      )
    }
    if (!away && (picked != null || selection == CellSelection.Pickable)) {
      val hang = Theme.sizes.orderMarkOverhang
      OrderMark(
        kind = picked?.let { OrderMarkKind.Numbered(it.position) } ?: OrderMarkKind.Empty,
        modifier =
          Modifier
            .align(Alignment.TopStart)
            .offset(x = -hang, y = -hang)
            .graphicsLayer {
              scaleX = mark.value
              scaleY = mark.value
            },
      )
    }
    if (starter != null) {
      val hang = Theme.sizes.orderMarkOverhang
      val target = Theme.sizes.touchTarget
      // The mark draws where a picked cell's number will, inside a touch target centred on it.
      val reach = (target - Theme.sizes.orderMark) / 2 + hang
      Box(
        modifier =
          Modifier
            .align(Alignment.TopStart)
            .offset(x = -reach, y = -reach)
            .size(target)
            .clickable(role = Role.Button, onClickLabel = startLabel) { starter() }
            // The cell's long-click action does the same for a screen reader, with the video named.
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
      ) {
        OrderMark(OrderMarkKind.Empty)
      }
    }
  }
}

@Composable
private fun BoxScope.CellPicture(
  picture: ImageBitmap?,
  cloud: Boolean,
  length: String,
  dimmed: Boolean,
) {
  picture?.let {
    Image(
      bitmap = it,
      contentDescription = null,
      modifier = Modifier.fillMaxSize(),
      contentScale = ContentScale.Crop,
      colorFilter = if (dimmed) MissingPicture else null,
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
    style = Theme.typography.caption,
  )
}

private const val OnShelfTilt = -5f

private class PreviewCell(
  val onShelf: Boolean = false,
  val away: Boolean = false,
  val inCloud: Boolean = false,
  val selection: CellSelection = CellSelection.Off,
  val starter: Boolean = false,
)

private class VideoCellProvider : PreviewParameterProvider<PreviewCell> {
  override val values =
    sequenceOf(
      PreviewCell(),
      PreviewCell(onShelf = true),
      PreviewCell(inCloud = true),
      PreviewCell(onShelf = true, inCloud = true),
      PreviewCell(away = true),
      PreviewCell(starter = true),
      PreviewCell(onShelf = true, starter = true),
      PreviewCell(selection = CellSelection.Pickable),
      PreviewCell(onShelf = true, selection = CellSelection.Picked(position = 2, of = 3)),
      PreviewCell(selection = CellSelection.Drained),
      PreviewCell(onShelf = true, selection = CellSelection.OnTape),
    )
}

@Preview
@Composable
private fun VideoCellPreview(
  @PreviewParameter(VideoCellProvider::class) cell: PreviewCell,
) {
  PreviewTheme(fillWindow = false) { PreviewVideoCell(cell) }
}

@LargeTextPreview
@Composable
private fun VideoCellLargeTextPreview() {
  PreviewTheme(fillWindow = false) {
    PreviewVideoCell(
      PreviewCell(onShelf = true, inCloud = true, selection = CellSelection.Picked(position = 2, of = 3)),
    )
  }
}

@Composable
private fun PreviewVideoCell(cell: PreviewCell) {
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
    modifier = Modifier.width(Theme.sizes.gridCellMin),
    selection = cell.selection,
    onStart = if (cell.starter) ({}) else null,
  )
}

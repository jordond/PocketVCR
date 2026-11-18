package com.pocketvcr.feature.library.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.pocketvcr.core.domain.tape.ShelfOrder
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.picture_members_only
import com.pocketvcr.resources.shelf_add
import com.pocketvcr.resources.shelf_sticker_new
import com.pocketvcr.resources.sleeve_not_added
import com.pocketvcr.ui.components.MemberChip
import com.pocketvcr.ui.components.SleeveLayout
import com.pocketvcr.ui.components.SleeveMeasures
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.components.SleevePrint
import com.pocketvcr.ui.components.TapeSleeve
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.rememberShelfGrid
import com.pocketvcr.ui.components.rememberSleeveMeasures
import com.pocketvcr.ui.components.tapeLength
import com.pocketvcr.ui.components.toTapeDate
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.FootStrip
import com.pocketvcr.ui.kit.PanelAnchor
import com.pocketvcr.ui.kit.bleed
import com.pocketvcr.ui.kit.bottomBarInset
import com.pocketvcr.ui.locals.LocalWindowClass
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.collectAsState
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

/** The sleeve that was tapped last, kept until the player opens for its tape. */
internal class TappedSleeve(
  val tape: TapeId,
  val origin: SleeveOrigin,
)

/**
 * Where a sleeve is laid out. Its origin is worked out when the sleeve is tapped, so scrolling the
 * shelf costs each sleeve nothing, and it is not state and never redraws.
 */
private class SleevePlace {
  var coordinates: LayoutCoordinates? = null
  var more: LayoutCoordinates? = null

  /** The position is not clipped to the screen, so a sleeve that is partly scrolled away keeps its size. */
  fun origin(
    measures: SleeveMeasures,
    print: SleevePrint,
  ): SleeveOrigin? =
    coordinates?.takeIf { it.isAttached }?.let {
      SleeveLayout.of(it.size.width.toFloat(), measures).origin(it.positionInRoot(), print)
    }
}

@Composable
internal fun TapeGrid(
  tapes: List<Tape>,
  order: ShelfOrder,
  summaries: Map<TapeId, TapeSummary>,
  pictures: Map<TapeId, ImageBitmap>,
  missing: Set<TapeId>,
  sticker: TapeId?,
  arrival: ShelfArrival?,
  full: Boolean,
  zone: TimeZone,
  actionsAnchor: PanelAnchor,
  dispatcher: Dispatcher<ShelfAction>,
) {
  val gridState = rememberLazyGridState()
  // A keyed grid holds on to the sleeve that was first; a new order starts at its own first sleeve.
  // Run before the layout that sees the new order, so it never shows the old place for a frame.
  val laidOutOrder = remember { ShownOrder(order) }
  SideEffect {
    if (laidOutOrder.order != order) {
      laidOutOrder.order = order
      gridState.requestScrollToItem(0)
    }
  }
  val slot = remember(arrival?.tape, tapes) { tapes.indexOfFirst { it.id == arrival?.tape } }
  LaunchedEffect(gridState, slot) {
    if (slot < 0) return@LaunchedEffect
    snapshotFlow { gridState.layoutInfo.totalItemsCount }.first { it > slot }
    if (!gridState.showsWhole(slot)) gridState.scrollToItem(slot)
  }
  val side = Theme.spacing.screenSide
  val bottomBar = bottomBarInset()
  val underButton = Theme.sizes.controlLarge + Theme.spacing.md + Theme.spacing.xl + bottomBar

  val grid = rememberShelfGrid()
  // The "New" sticker overhangs a sleeve's top, and the grid cuts what is past its own top. The grid
  // reaches up into the sort control's bottom padding, and no further, so the sticker clears it.
  val stickerRoom = Theme.spacing.xs

  BoxWithConstraints(Modifier.fillMaxSize()) {
    LazyVerticalGrid(
      columns = GridCells.Fixed(grid.columns(constraints.maxWidth.toFloat())),
      state = gridState,
      modifier = Modifier.bleed(top = stickerRoom).fillMaxSize(),
      contentPadding =
        PaddingValues(start = side, top = Theme.spacing.xs + stickerRoom, end = side, bottom = underButton),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap),
    ) {
      items(tapes, key = { tape -> tape.id.value }) { tape ->
        ShelfSleeve(
          tape = tape,
          summary = summaries[tape.id] ?: tape.summary(),
          picture = pictures[tape.id],
          available = tape.id !in missing,
          new = sticker == tape.id,
          arrival = arrival?.takeIf { it.tape == tape.id },
          zone = zone,
          actionsAnchor = actionsAnchor,
          dispatcher = dispatcher,
        )
      }
    }
    // A button across a large window is a bar, so there it is as wide as its label, in the end corner.
    val large = LocalWindowClass.current.large
    // A fade to a colour looks muddy over white sleeves, so the button stands on a solid foot strip.
    FootStrip(Modifier.align(Alignment.BottomCenter)) {
      val membersOnly = stringResource(Res.string.picture_members_only)
      Button(
        text = Res.string.shelf_add,
        onClick = dispatcher.rememberRelay(ShelfAction.AddVideo),
        modifier =
          Modifier
            .align(Alignment.BottomEnd)
            .padding(horizontal = side, vertical = Theme.spacing.md)
            .then(if (full) Modifier.semantics { stateDescription = membersOnly } else Modifier),
        size = ButtonSize.Large,
        fullWidth = !large,
        leadingIcon = Icons.Add,
        trailing = if (full) ({ MemberChip() }) else null,
      )
    }
  }
}

private class ShownOrder(
  var order: ShelfOrder,
)

/** Whether the whole of item [index] is on the screen, above the content padding that the add button covers. */
private fun LazyGridState.showsWhole(index: Int): Boolean {
  val info = layoutInfo
  val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return false
  return item.offset.y >= 0 && item.offset.y + item.size.height <= info.viewportEndOffset - info.afterContentPadding
}

/**
 * One tape on the shelf. It is its own composable so that a change to another tape, such as its
 * picture arriving, skips this one. A tape that is on its way to the shelf has an [arrival].
 */
@Composable
private fun ShelfSleeve(
  tape: Tape,
  summary: TapeSummary,
  picture: ImageBitmap?,
  available: Boolean,
  new: Boolean,
  arrival: ShelfArrival?,
  zone: TimeZone,
  actionsAnchor: PanelAnchor,
  dispatcher: Dispatcher<ShelfAction>,
) {
  val made = remember(tape.shotAt, zone) { tape.shotAt.toTapeDate(zone) }
  val concealed = arrival?.concealed == true
  val place = remember { SleevePlace() }
  val openActions = {
    if (!concealed) {
      actionsAnchor.anchorTo(place.more)
      dispatcher(ShelfAction.OpenActions(tape.id))
    }
  }
  val measures = rememberSleeveMeasures()
  val shown = arrival?.picture ?: picture
  val running = summary.running.tapeLength()
  val notAdded = summary.notAdded
  val print =
    SleevePrint(
      name = tape.name ?: made.date(),
      secondLine = summary.secondLine(tape, made),
      duration = if (notAdded > 0) stringResource(Res.string.sleeve_not_added, notAdded) else running,
      sleeveColor = tape.sleeve.color,
      picture = shown,
      style = tape.sleeveStyle,
      stickers = tape.stickers,
      blocks = summary.blocks,
      secondLineDanger = summary.secondLineDanger,
      durationDanger = notAdded > 0,
    )
  val report = { place.origin(measures, print)?.let { dispatcher(ShelfAction.Arrived(tape.id, it)) } }
  // The print can change with nothing moving, which no layout callback reports.
  if (arrival?.reports == true) SideEffect { report() }
  TapeSleeve(
    modifier =
      Modifier
        .onPlaced { place.coordinates = it }
        .then(if (arrival?.reports == true) Modifier.onGloballyPositioned { report() } else Modifier)
        .graphicsLayer { alpha = if (concealed) 0f else 1f },
    name = print.name,
    secondLine = print.secondLine,
    duration = print.duration,
    sleeveColor = print.sleeveColor,
    style = print.style,
    stickers = print.stickers,
    blocks = print.blocks,
    secondLineDanger = print.secondLineDanger,
    durationDanger = print.durationDanger,
    onClick = { if (!concealed) dispatcher(ShelfAction.Play(tape.id, place.origin(measures, print))) },
    onLongClick = openActions,
    onMoreClick = openActions,
    moreModifier = Modifier.onPlaced { place.more = it },
    available = available,
    sticker = if (new && !concealed) stringResource(Res.string.shelf_sticker_new) else null,
    thumbnail = shown?.let { { LabelPicture(it) } },
  )
}

@Composable
private fun LabelPicture(picture: ImageBitmap) {
  Image(bitmap = picture, contentDescription = null, contentScale = ContentScale.Crop)
}

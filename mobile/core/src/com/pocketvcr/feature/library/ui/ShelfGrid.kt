package com.pocketvcr.feature.library.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.shelf_sticker_new
import com.pocketvcr.resources.sleeve_not_added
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
import com.pocketvcr.ui.kit.PanelAnchor
import com.pocketvcr.ui.kit.bleed
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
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
internal class SleevePlace {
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

/** The Sleeves view: face-out sleeves, as many across as fit. */
@Composable
internal fun TapeGrid(
  shelf: ShelfTapes,
  actionsAnchor: PanelAnchor,
  dispatcher: Dispatcher<ShelfAction>,
) {
  val gridState = rememberLazyGridState()
  val tapes = shelf.tapes
  ResetOnNewOrder(shelf.order) { gridState.requestScrollToItem(0) }
  ShowArrivingFlyer(shelf.flyer != null, gridState)
  val before = shelf.itemsBeforeTapes
  val slot =
    remember(shelf.arrival?.tape, tapes, before) {
      tapes.indexOfFirst { it.id == shelf.arrival?.tape }.let { if (it < 0) it else it + before }
    }
  ScrollToArrival(
    index = slot,
    count = { gridState.layoutInfo.totalItemsCount },
    showsWhole = gridState::showsWhole,
    scrollTo = { gridState.scrollToItem(it) },
  )
  val side = Theme.spacing.screenSide
  val grid = rememberShelfGrid()
  // The "New" sticker overhangs a sleeve's top, and the grid cuts what is past its own top. The grid
  // reaches up into the sort control's bottom padding, and no further, so the sticker clears it.
  val stickerRoom = Theme.spacing.xs
  val motion = shelfItemMotion()
  val flyerMotion = flyerMotion()

  BoxWithConstraints(Modifier.fillMaxSize()) {
    LazyVerticalGrid(
      columns = GridCells.Fixed(grid.columns(constraints.maxWidth.toFloat())),
      state = gridState,
      modifier = Modifier.bleed(top = stickerRoom).fillMaxSize(),
      contentPadding =
        PaddingValues(start = side, top = Theme.spacing.xs + stickerRoom, end = side, bottom = shelfFootRoom()),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap),
    ) {
      shelf.flyer?.let { flyer ->
        item(key = FlyerKey, span = { GridItemSpan(maxLineSpan) }) {
          ShelfFlyer(
            flyer,
            dispatcher,
            Modifier.animateItem(flyerMotion.fadeIn, flyerMotion.placement, flyerMotion.fadeOut),
          )
        }
      }
      items(tapes, key = { tape -> tape.id.value }) { tape ->
        ShelfSleeve(
          tape = tape,
          summary = shelf.summaryOf(tape),
          picture = shelf.pictures[tape.id],
          available = tape.id !in shelf.missing,
          new = shelf.sticker == tape.id,
          arrival = shelf.arrivalOf(tape),
          zone = shelf.zone,
          actionsAnchor = actionsAnchor,
          dispatcher = dispatcher,
          modifier = Modifier.animateItem(motion.fadeIn, motion.placement, motion.fadeOut),
        )
      }
    }
  }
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
  modifier: Modifier = Modifier,
) {
  val concealed = arrival?.concealed == true
  val place = remember { SleevePlace() }
  val openActions = {
    if (!concealed) {
      actionsAnchor.anchorTo(place.more)
      dispatcher(ShelfAction.OpenActions(tape.id))
    }
  }
  val measures = rememberSleeveMeasures()
  val print = shelfPrint(tape, summary, arrival?.picture ?: picture, zone)
  val report = { place.origin(measures, print)?.let { dispatcher(ShelfAction.Arrived(tape.id, it)) } }
  // The print can change with nothing moving, which no layout callback reports.
  if (arrival?.reports == true) SideEffect { report() }
  TapeSleeve(
    modifier =
      modifier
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
    thumbnail = print.picture?.let { { LabelPicture(it) } },
  )
}

/** What a tape's sleeve, spine or card says, as every view of the shelf prints it. */
@Composable
internal fun shelfPrint(
  tape: Tape,
  summary: TapeSummary,
  picture: ImageBitmap?,
  zone: TimeZone,
): SleevePrint {
  val made = remember(tape.shotAt, zone) { tape.shotAt.toTapeDate(zone) }
  val notAdded = summary.notAdded
  return SleevePrint(
    name = tape.name ?: made.date(),
    secondLine = summary.secondLine(tape, made),
    duration =
      if (notAdded >
        0
      ) {
        stringResource(Res.string.sleeve_not_added, notAdded)
      } else {
        summary.running.tapeLength()
      },
    sleeveColor = tape.sleeve.color,
    picture = picture,
    style = tape.sleeveStyle,
    stickers = tape.stickers,
    blocks = summary.blocks,
    secondLineDanger = summary.secondLineDanger,
    durationDanger = notAdded > 0,
  )
}

@Composable
internal fun LabelPicture(picture: ImageBitmap) {
  Image(bitmap = picture, contentDescription = null, contentScale = ContentScale.Crop)
}

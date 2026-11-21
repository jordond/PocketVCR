package com.pocketvcr.feature.library.ui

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.shelf_sticker_new
import com.pocketvcr.ui.components.TapeCard
import com.pocketvcr.ui.components.rememberShelfGrid
import com.pocketvcr.ui.kit.PanelAnchor
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

/**
 * The Grid view: a plain picture grid, one column more than the Sleeves view has at the
 * same width, so the most tapes are seen at a glance.
 */
@Composable
internal fun TapePictureGrid(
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
  val motion = shelfItemMotion()
  val flyerMotion = flyerMotion()

  BoxWithConstraints(Modifier.fillMaxSize()) {
    LazyVerticalGrid(
      columns = GridCells.Fixed(grid.columns(constraints.maxWidth.toFloat()) + 1),
      state = gridState,
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = side, top = Theme.spacing.xs, end = side, bottom = shelfFootRoom()),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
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
        GridCard(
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

/** One tape of the grid, its own composable so that a change to another tape skips this one. */
@Composable
private fun GridCard(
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
  val place = remember { ItemPlace() }
  val print = shelfPrint(tape, summary, arrival?.picture ?: picture, zone)
  TapeCard(
    name = print.name,
    secondLine = print.secondLine,
    duration = print.duration,
    sleeveColor = print.sleeveColor,
    // A card has no tape in it to pull out, so the player's takeover starts from below.
    onClick = { if (!concealed) dispatcher(ShelfAction.Play(tape.id, origin = null)) },
    modifier = modifier.then(landingModifier(tape.id, arrival, place, print, dispatcher)),
    available = available,
    new = if (new && !concealed) stringResource(Res.string.shelf_sticker_new) else null,
    onLongClick = {
      if (!concealed) {
        actionsAnchor.anchorTo(place.coordinates)
        dispatcher(ShelfAction.OpenActions(tape.id))
      }
    },
    blocks = print.blocks,
    secondLineDanger = print.secondLineDanger,
    durationDanger = print.durationDanger,
    thumbnail = print.picture?.let { { LabelPicture(it) } },
  )
}

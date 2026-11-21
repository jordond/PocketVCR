package com.pocketvcr.feature.library.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.min
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.shelf_sticker_new
import com.pocketvcr.ui.components.CasePart
import com.pocketvcr.ui.components.TapeSpine
import com.pocketvcr.ui.components.WoodShelfSlice
import com.pocketvcr.ui.components.rememberWoodCase
import com.pocketvcr.ui.components.shortTapeLength
import com.pocketvcr.ui.kit.PanelAnchor
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

/** How far the leaning tape is tipped onto its neighbour, in degrees. */
private const val LeanDegrees = -9f

/** The items of the list that come before the first row of spines, after the flyer: the top of the case. */
private const val ItemsBeforeRows = 1

/**
 * The tapes of [tapes] in rows of [perRow], in order, the last row short. An empty shelf has no
 * rows, and a row is never empty.
 */
internal fun shelfRows(
  tapes: List<Tape>,
  perRow: Int,
): List<List<Tape>> = tapes.chunked(perRow.coerceAtLeast(1))

/**
 * Whether the last tape of [row] leans on the one beside it: only on a short last row, and
 * only where it has a neighbour to lean on.
 */
internal fun leans(
  row: List<Tape>,
  last: Boolean,
  perRow: Int,
): Boolean = last && row.size in 2 until perRow

/**
 * The Shelf view: a wooden case with the tapes standing spine out, a row of them on each
 * plank, as many to a row as fit. Wider screens get more to a row and not wider spines. The last
 * row stays partly empty, and one more empty compartment under it shows there is room. Each row is
 * one item of the list, so a long shelf composes only what is on the screen, and each item draws
 * its own part of the frame so the case is seamless as it scrolls.
 */
@Composable
internal fun TapeShelf(
  shelf: ShelfTapes,
  pulled: TapeId?,
  onPull: (TapeId, Rect, Float) -> Unit,
  actionsAnchor: PanelAnchor,
  dispatcher: Dispatcher<ShelfAction>,
) {
  val listState = rememberLazyListState()
  ResetOnNewOrder(shelf.order) { listState.requestScrollToItem(0) }
  ShowArrivingFlyer(shelf.flyer != null, listState)
  val case = rememberWoodCase()
  val caseMax = Theme.sizes.shelfCaseMax
  val minSide = Theme.spacing.sm
  val motion = shelfItemMotion()
  val flyerMotion = flyerMotion()

  BoxWithConstraints(Modifier.fillMaxSize()) {
    // The case is centred once the window is wider than its widest.
    val caseWidth = min(maxWidth - minSide * 2, caseMax)
    val side = (maxWidth - caseWidth) / 2
    val perRow = case.spinesPerRow(with(LocalDensity.current) { caseWidth.toPx() })
    val rows = remember(shelf.tapes, perRow) { shelfRows(shelf.tapes, perRow) }
    val slot =
      remember(shelf.arrival?.tape, shelf.tapes, perRow) {
        val index = shelf.tapes.indexOfFirst { it.id == shelf.arrival?.tape }
        if (index < 0) -1 else index / perRow + ItemsBeforeRows + shelf.itemsBeforeTapes
      }
    ScrollToArrival(
      index = slot,
      count = { listState.layoutInfo.totalItemsCount },
      showsWhole = listState::showsWhole,
      scrollTo = { listState.scrollToItem(it) },
    )
    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = side, top = Theme.spacing.md, end = side, bottom = shelfFootRoom()),
    ) {
      shelf.flyer?.let { flyer ->
        item(key = FlyerKey) {
          ShelfFlyer(
            flyer,
            dispatcher,
            Modifier
              .animateItem(flyerMotion.fadeIn, flyerMotion.placement, flyerMotion.fadeOut)
              .padding(bottom = Theme.spacing.md),
          )
        }
      }
      item(key = CaseTopKey) {
        WoodShelfSlice(
          CasePart.Top,
          modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = motion.placement, fadeOutSpec = null),
        )
      }
      // A row is a plank of the case, so it is keyed by where it is; the tapes move along the planks.
      itemsIndexed(rows, key = { index, _ -> RowKey + index }) { index, row ->
        val leaning = leans(row, last = index == rows.lastIndex, perRow = perRow)
        WoodShelfSlice(
          CasePart.Compartment,
          row = index,
          modifier = Modifier.animateItem(motion.fadeIn, motion.placement, motion.fadeOut),
        ) {
          row.forEachIndexed { position, tape ->
            key(tape.id) {
              ShelfSpine(
                tape = tape,
                summary = shelf.summaryOf(tape),
                picture = shelf.pictures[tape.id],
                available = tape.id !in shelf.missing,
                new = shelf.sticker == tape.id,
                lean = leaning && position == row.lastIndex,
                taken = pulled == tape.id,
                onPull = onPull,
                arrival = shelf.arrivalOf(tape),
                zone = shelf.zone,
                actionsAnchor = actionsAnchor,
                dispatcher = dispatcher,
              )
            }
          }
        }
      }
      item(key = CaseRoomKey) {
        WoodShelfSlice(
          CasePart.Compartment,
          plank = false,
          row = rows.size,
          modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = motion.placement, fadeOutSpec = null),
        )
      }
      item(key = CaseBottomKey) {
        WoodShelfSlice(
          CasePart.Bottom,
          modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = motion.placement, fadeOutSpec = null),
        )
      }
    }
  }
}

private const val CaseTopKey = "case-top"
private const val CaseRoomKey = "case-room"
private const val CaseBottomKey = "case-bottom"
private const val RowKey = "row-"

/**
 * One tape standing in the case, its own composable so that a change to another tape skips this
 * one. A tap takes it off the case into the hand; a long press opens its actions.
 * The tape that [lean]s is tipped onto its neighbour from its bottom corner, the one exception to
 * hardware standing straight (design-system.md section 4).
 */
@Composable
private fun ShelfSpine(
  tape: Tape,
  summary: TapeSummary,
  picture: ImageBitmap?,
  available: Boolean,
  new: Boolean,
  lean: Boolean,
  taken: Boolean,
  onPull: (TapeId, Rect, Float) -> Unit,
  arrival: ShelfArrival?,
  zone: TimeZone,
  actionsAnchor: PanelAnchor,
  dispatcher: Dispatcher<ShelfAction>,
) {
  val concealed = arrival?.concealed == true
  val place = remember { ItemPlace() }
  val print = shelfPrint(tape, summary, arrival?.picture ?: picture, zone)
  TapeSpine(
    name = print.name,
    duration = summary.running.shortTapeLength(),
    sleeveColor = print.sleeveColor,
    onClick = {
      if (!concealed) place.bounds()?.let { onPull(tape.id, it, if (lean) LeanDegrees else 0f) }
    },
    modifier =
      Modifier
        .then(if (lean) Modifier.padding(start = Theme.sizes.spineLean) else Modifier)
        // Placed before the lean, so its bounds are the slot as laid out, which the pull tilts itself.
        .then(landingModifier(tape.id, arrival, place, print, dispatcher))
        .graphicsLayer {
          if (lean) {
            transformOrigin = TransformOrigin(1f, 1f)
            rotationZ = LeanDegrees
          }
        }
        // Its slot stays empty while it is in hand.
        .graphicsLayer { alpha = if (taken) 0f else 1f },
    available = available,
    sticker = if (new && !concealed) stringResource(Res.string.shelf_sticker_new) else null,
    onLongClick = {
      if (!concealed) {
        actionsAnchor.anchorTo(place.coordinates)
        dispatcher(ShelfAction.OpenActions(tape.id))
      }
    },
    blocks = print.blocks,
    durationDanger = print.durationDanger,
  )
}

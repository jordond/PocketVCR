package com.pocketvcr.feature.library.ui.shelf.components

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
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.min
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.designsystem.kit.overlay.PanelAnchor
import com.pocketvcr.designsystem.kit.overlay.rememberPanelAnchor
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.common.TapeSummary
import com.pocketvcr.feature.library.ui.previewFlyer
import com.pocketvcr.feature.library.ui.previewSeveralTapes
import com.pocketvcr.feature.library.ui.previewShelfTapes
import com.pocketvcr.feature.library.ui.previewTapes
import com.pocketvcr.feature.library.ui.shelf.ShelfAction
import com.pocketvcr.feature.library.ui.shelf.ShelfArrival
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.shelf_sticker_new
import com.pocketvcr.ui.copy.shortTapeLength
import com.pocketvcr.ui.sleeve.CaseSlice
import com.pocketvcr.ui.sleeve.TapeSpine
import com.pocketvcr.ui.sleeve.WoodShelfSlice
import com.pocketvcr.ui.sleeve.rememberWoodCase
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

private const val LeanDegrees = -9f

// After the flyer: the top of the case.
private const val ItemsBeforeRows = 1

internal fun shelfRows(
  tapes: List<Tape>,
  perRow: Int,
): List<List<Tape>> = tapes.chunked(perRow.coerceAtLeast(1))

internal fun rowLeans(
  row: List<Tape>,
  last: Boolean,
  perRow: Int,
): Boolean = last && row.size in 2 until perRow

/**
 * Makes each row one list item that draws its own part of the frame, so the case is seamless as it scrolls.
 */
@Composable
internal fun TapeShelf(
  shelf: ShelfTapes,
  pulled: TapeId?,
  onPull: (TapeId, Rect, Float) -> Unit,
  actionsAnchor: PanelAnchor,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()
  ResetOnNewOrder(shelf.order) { listState.requestScrollToItem(0) }
  ShowArrivingFlyer(shelf.flyer != null, listState)
  val case = rememberWoodCase()
  val caseMax = Theme.sizes.shelfCaseMax
  val minSide = Theme.spacing.sm
  val motion = shelfItemMotion()
  val flyerMotion = flyerMotion()

  BoxWithConstraints(modifier.fillMaxSize()) {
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
          CaseSlice.Top,
          modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = motion.placement, fadeOutSpec = null),
        )
      }
      // A row is a plank of the case, so it is keyed by where it is; the tapes move along the planks.
      itemsIndexed(rows, key = { index, _ -> RowKey + index }) { index, row ->
        val leaning = rowLeans(row, last = index == rows.lastIndex, perRow = perRow)
        WoodShelfSlice(
          CaseSlice.Compartment,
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
          CaseSlice.Compartment,
          plank = false,
          row = rows.size,
          modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = motion.placement, fadeOutSpec = null),
        )
      }
      item(key = CaseBottomKey) {
        WoodShelfSlice(
          CaseSlice.Bottom,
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
 * Stays its own composable so a change to another tape skips this one. The tape that [lean]s is the
 * one exception to hardware standing straight (design-system.md section 4).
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
        .landing(tape.id, arrival, place, print, dispatcher)
        .graphicsLayer {
          if (lean) {
            transformOrigin = TransformOrigin(1f, 1f)
            rotationZ = LeanDegrees
          }
        }.graphicsLayer { alpha = if (taken) 0f else 1f },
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

private class TapeShelfProvider : PreviewParameterProvider<ShelfTapes> {
  override val values =
    sequenceOf(
      previewTapes(1).let { previewShelfTapes(it, sticker = it.first().id) },
      previewTapes(11).let { previewShelfTapes(it, missing = setOf(it[2].id)) },
      previewShelfTapes(previewSeveralTapes(notReady = 2), flyer = previewFlyer()),
    )
}

@WindowPreviews
@Composable
private fun TapeShelfPreview(
  @PreviewParameter(TapeShelfProvider::class) shelf: ShelfTapes,
) {
  PreviewTheme {
    TapeShelf(shelf, pulled = null, onPull = { _, _, _ -> }, actionsAnchor = rememberPanelAnchor(), dispatcher = {})
  }
}

@LargeTextPreview
@Composable
private fun TapeShelfLargeTextPreview() {
  PreviewTheme {
    TapeShelf(
      previewShelfTapes(previewTapes(5)),
      pulled = null,
      onPull = { _, _, _ -> },
      actionsAnchor = rememberPanelAnchor(),
      dispatcher = {},
    )
  }
}

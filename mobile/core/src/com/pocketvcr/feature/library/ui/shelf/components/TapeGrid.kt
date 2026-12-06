package com.pocketvcr.feature.library.ui.shelf.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.designsystem.kit.layout.bleed
import com.pocketvcr.designsystem.kit.overlay.PanelAnchor
import com.pocketvcr.designsystem.kit.overlay.rememberPanelAnchor
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.common.TapeSummary
import com.pocketvcr.feature.library.ui.common.secondLine
import com.pocketvcr.feature.library.ui.common.secondLineDanger
import com.pocketvcr.feature.library.ui.previewFlyer
import com.pocketvcr.feature.library.ui.previewSeveralTapes
import com.pocketvcr.feature.library.ui.previewShelfTapes
import com.pocketvcr.feature.library.ui.previewTapes
import com.pocketvcr.feature.library.ui.shelf.ShelfAction
import com.pocketvcr.feature.library.ui.shelf.ShelfArrival
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.shelf_sticker_new
import com.pocketvcr.resources.sleeve_not_added
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.copy.toTapeDate
import com.pocketvcr.ui.sleeve.SleeveLayout
import com.pocketvcr.ui.sleeve.SleeveMeasures
import com.pocketvcr.ui.sleeve.SleeveOrigin
import com.pocketvcr.ui.sleeve.SleevePrint
import com.pocketvcr.ui.sleeve.TapeSleeve
import com.pocketvcr.ui.sleeve.color
import com.pocketvcr.ui.sleeve.rememberShelfGrid
import com.pocketvcr.ui.sleeve.rememberSleeveMeasures
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

/**
 * Keeps the sleeve tapped last until the player opens for its tape.
 */
internal class TappedSleeve(
  val tape: TapeId,
  val origin: SleeveOrigin,
)

/**
 * Works the origin out on tap and is not state, so scrolling the shelf costs each sleeve nothing.
 */
internal class SleevePlace {
  var coordinates: LayoutCoordinates? = null
  var more: LayoutCoordinates? = null

  /**
   * Gives a position not clipped to the screen, so a sleeve partly scrolled away keeps its size.
   */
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
  shelf: ShelfTapes,
  actionsAnchor: PanelAnchor,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  val gridState = rememberShelfGridState(shelf)
  val tapes = shelf.tapes
  val side = Theme.spacing.screenSide
  val grid = rememberShelfGrid()
  // The "New" sticker overhangs a sleeve's top, and the grid cuts what is past its own top. The grid
  // reaches up into the sort control's bottom padding, and no further, so the sticker clears it.
  val stickerRoom = Theme.spacing.xs
  val motion = shelfItemMotion()
  val flyerMotion = flyerMotion()

  BoxWithConstraints(modifier.fillMaxSize()) {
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

// Its own composable so a change to another tape, such as its picture arriving, skips this one.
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
  val report = {
    place.origin(measures, print)?.let {
      dispatcher(
        ShelfAction.Arrived(
          tape.id,
          it,
          arrival?.begins == true,
        ),
      )
    }
  }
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
    case = print.case,
    onClick = { if (!concealed) dispatcher(ShelfAction.Play(tape.id, place.origin(measures, print))) },
    onLongClick = openActions,
    onMoreClick = openActions,
    moreModifier = Modifier.onPlaced { place.more = it },
    available = available,
    sticker = if (new && !concealed) stringResource(Res.string.shelf_sticker_new) else null,
    thumbnail = print.picture?.let { { LabelPicture(it) } },
  )
}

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
    case = tape.case,
  )
}

@Composable
internal fun LabelPicture(
  picture: ImageBitmap,
  modifier: Modifier = Modifier,
) {
  Image(bitmap = picture, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
}

private class TapeGridProvider : PreviewParameterProvider<ShelfTapes> {
  override val values =
    sequenceOf(
      previewTapes(1).let { previewShelfTapes(it, sticker = it.first().id) },
      previewTapes(8).let { previewShelfTapes(it, missing = setOf(it[2].id)) },
      previewShelfTapes(previewSeveralTapes(notReady = 2), flyer = previewFlyer()),
    )
}

@WindowPreviews
@Composable
private fun TapeGridPreview(
  @PreviewParameter(TapeGridProvider::class) shelf: ShelfTapes,
) {
  PreviewTheme { TapeGrid(shelf, actionsAnchor = rememberPanelAnchor(), dispatcher = {}) }
}

@LargeTextPreview
@Composable
private fun TapeGridLargeTextPreview() {
  PreviewTheme {
    TapeGrid(previewShelfTapes(previewTapes(4)), actionsAnchor = rememberPanelAnchor(), dispatcher = {})
  }
}

package com.pocketvcr.feature.library.ui.shelf.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.tape.Tape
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
import com.pocketvcr.ui.sleeve.TapeCard
import com.pocketvcr.ui.sleeve.rememberShelfGrid
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

/**
 * Lays out one column more than the Sleeves view, so the most tapes are seen at a glance.
 */
@Composable
internal fun TapePictureGrid(
  shelf: ShelfTapes,
  actionsAnchor: PanelAnchor,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  val gridState = rememberShelfGridState(shelf)
  val tapes = shelf.tapes
  val side = Theme.spacing.screenSide
  val grid = rememberShelfGrid()
  val motion = shelfItemMotion()
  val flyerMotion = flyerMotion()

  BoxWithConstraints(modifier.fillMaxSize()) {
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

// Its own composable so a change to another tape skips this one.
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
    modifier = modifier.landing(tape.id, arrival, place, print, dispatcher),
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

private class TapePictureGridProvider : PreviewParameterProvider<ShelfTapes> {
  override val values =
    sequenceOf(
      previewTapes(1).let { previewShelfTapes(it, sticker = it.first().id) },
      previewTapes(11).let { previewShelfTapes(it, missing = setOf(it[2].id)) },
      previewShelfTapes(previewSeveralTapes(notReady = 2), flyer = previewFlyer()),
    )
}

@WindowPreviews
@Composable
private fun TapePictureGridPreview(
  @PreviewParameter(TapePictureGridProvider::class) shelf: ShelfTapes,
) {
  PreviewTheme { TapePictureGrid(shelf, actionsAnchor = rememberPanelAnchor(), dispatcher = {}) }
}

@LargeTextPreview
@Composable
private fun TapePictureGridLargeTextPreview() {
  PreviewTheme {
    TapePictureGrid(previewShelfTapes(previewTapes(4)), actionsAnchor = rememberPanelAnchor(), dispatcher = {})
  }
}

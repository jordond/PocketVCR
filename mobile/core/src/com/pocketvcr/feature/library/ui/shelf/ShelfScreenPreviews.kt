package com.pocketvcr.feature.library.ui.shelf

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.shelf.ShelfOrder
import com.pocketvcr.core.model.tape.shelf.ShelfView
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.feature.library.ui.common.summary
import com.pocketvcr.feature.library.ui.previewFlyer
import com.pocketvcr.feature.library.ui.previewSeveralTapes
import com.pocketvcr.feature.library.ui.previewTapes
import kotlinx.datetime.TimeZone

private class PreviewShelf(
  val content: ShelfContent,
  val tapes: List<Tape> = emptyList(),
  val actionsFor: Tape? = null,
  val missing: Set<TapeId> = emptySet(),
  val asking: Tape? = null,
  val askingOutside: Boolean = false,
  val sticker: TapeId? = null,
  val export: ExportState.Running? = null,
  val gone: Set<PartId> = emptySet(),
  val notAdded: Map<TapeId, Int> = emptyMap(),
  val view: ShelfView = ShelfView.Sleeves,
  val storeButton: StoreButton? = null,
  val flyer: PromoFlyer? = null,
)

// Every tape but the sticker's counts as played.
private fun PreviewShelf.state(): ShelfModel.State =
  ShelfModel.State(
    phase =
      when (content) {
        ShelfContent.Failed -> ShelfModel.Phase.Failed
        ShelfContent.Spinner, ShelfContent.Blank -> ShelfModel.Phase.Loading
        ShelfContent.Empty, ShelfContent.Tapes -> ShelfModel.Phase.Loaded
      },
    slow = content == ShelfContent.Spinner,
    order = ShelfOrder.RecentlyPlayed,
    view = view,
    tapes = tapes.map { if (it.id == sticker) it else it.copy(lastPlayedAt = it.addedAt) },
    goneParts = tapes.associate { tape -> tape.id to tape.parts.mapTo(mutableSetOf()) { it.id }.intersect(gone) },
    missing = missing,
    outside = setOfNotNull(asking?.id?.takeIf { askingOutside }),
    asking = asking,
    actionsFor = actionsFor,
    summaries = tapes.associate { it.id to it.summary(gone = gone, notAdded = notAdded[it.id] ?: 0) },
    export = export,
    storeButton = storeButton,
    flyer = flyer,
  )

private fun previewStore(): Sequence<PreviewShelf> =
  sequenceOf(
    PreviewShelf(ShelfContent.Tapes, tapes = previewTapes(3), storeButton = StoreButton()),
    PreviewShelf(
      ShelfContent.Tapes,
      tapes = previewTapes(3),
      storeButton = StoreButton(PromoId("horror-launch"), fresh = true),
    ),
  ) +
    ShelfView.entries.asSequence().map { view ->
      PreviewShelf(
        ShelfContent.Tapes,
        tapes = previewTapes(6),
        view = view,
        storeButton = StoreButton(),
        flyer = previewFlyer(),
      )
    }

private fun previewViews(view: ShelfView): Sequence<PreviewShelf> {
  val long = { tapes: List<Tape> ->
    listOf(tapes.first().copy(name = "Grandma and grandpa's anniversary party")) +
      tapes.drop(1)
  }
  return sequenceOf(
    previewTapes(1).let { PreviewShelf(ShelfContent.Tapes, tapes = it, sticker = it.first().id, view = view) },
    long(previewTapes(8)).let { PreviewShelf(ShelfContent.Tapes, tapes = it, missing = setOf(it[2].id), view = view) },
    long(previewTapes(11)).let {
      PreviewShelf(ShelfContent.Tapes, tapes = it, sticker = it.first().id, missing = setOf(it[2].id), view = view)
    },
    previewSeveralTapes().let {
      PreviewShelf(ShelfContent.Tapes, tapes = it, gone = setOf(it.first().parts[1].id), view = view)
    },
  )
}

private class ShelfProvider : PreviewParameterProvider<PreviewShelf> {
  override val values =
    sequenceOf(
      PreviewShelf(ShelfContent.Empty, view = ShelfView.Sleeves),
      PreviewShelf(ShelfContent.Empty, view = ShelfView.Shelf),
      PreviewShelf(ShelfContent.Empty, view = ShelfView.Grid),
      previewTapes(3).let { PreviewShelf(ShelfContent.Tapes, tapes = it, sticker = it.first().id) },
      previewTapes(12).let {
        PreviewShelf(
          content = ShelfContent.Tapes,
          tapes = it,
          missing = setOf(it[1].id),
          export = ExportState.Running(tape = it.first().id, fraction = 0.4f, remaining = null),
        )
      },
      previewTapes(3).let { PreviewShelf(ShelfContent.Tapes, tapes = it, actionsFor = it.first()) },
      previewTapes(3).let {
        PreviewShelf(
          content = ShelfContent.Tapes,
          tapes = it,
          missing = setOf(it.first().id),
          asking = it.first(),
          askingOutside = true,
        )
      },
      previewSeveralTapes().let { PreviewShelf(ShelfContent.Tapes, tapes = it) },
      previewSeveralTapes(notReady = 2).let { PreviewShelf(ShelfContent.Tapes, tapes = it) },
      previewSeveralTapes().let { PreviewShelf(ShelfContent.Tapes, tapes = it, gone = setOf(it.first().parts[1].id)) },
      previewSeveralTapes().let { PreviewShelf(ShelfContent.Tapes, tapes = it, notAdded = mapOf(it.first().id to 1)) },
      previewSeveralTapes().let { PreviewShelf(ShelfContent.Tapes, tapes = it, actionsFor = it.first()) },
      PreviewShelf(ShelfContent.Spinner),
      PreviewShelf(ShelfContent.Failed),
    ) + previewViews(ShelfView.Shelf) + previewViews(ShelfView.Grid) + previewStore()
}

@WindowPreviews
@Composable
private fun ShelfScreenPreview(
  @PreviewParameter(ShelfProvider::class) shelf: PreviewShelf,
) {
  PreviewTheme { ShelfScreen(state = shelf.state(), arrival = null, zone = TimeZone.UTC, dispatcher = {}) }
}

@LargeTextPreview
@Composable
private fun ShelfScreenLargeTextPreview() {
  val shelf = previewTapes(3).let { PreviewShelf(ShelfContent.Tapes, tapes = it, sticker = it.first().id) }
  PreviewTheme {
    ShelfScreen(state = shelf.state(), arrival = null, zone = TimeZone.UTC, dispatcher = {})
  }
}

private class ShelfHolidayProvider : PreviewParameterProvider<PreviewShelf> {
  override val values =
    ShelfView.entries.asSequence().map { view ->
      previewTapes(6).let { PreviewShelf(ShelfContent.Tapes, tapes = it, sticker = it.first().id, view = view) }
    } + PreviewShelf(ShelfContent.Empty, view = ShelfView.Shelf)
}

@WindowPreviews
@Composable
private fun ShelfScreenHolidayPreview(
  @PreviewParameter(ShelfHolidayProvider::class) shelf: PreviewShelf,
) {
  PreviewTheme(holiday = true) {
    ShelfScreen(state = shelf.state(), arrival = null, zone = TimeZone.UTC, dispatcher = {})
  }
}

@WindowPreviews
@Composable
private fun ShelfScreenHolidayOffPreview() {
  val shelf = previewTapes(6).let { PreviewShelf(ShelfContent.Tapes, tapes = it, sticker = it.first().id) }
  PreviewTheme(holiday = false) {
    ShelfScreen(state = shelf.state(), arrival = null, zone = TimeZone.UTC, dispatcher = {})
  }
}

@LargeTextPreview
@Composable
private fun ShelfScreenHolidayLargeTextPreview() {
  val shelf = previewTapes(3).let { PreviewShelf(ShelfContent.Tapes, tapes = it, sticker = it.first().id) }
  PreviewTheme(holiday = true) {
    ShelfScreen(state = shelf.state(), arrival = null, zone = TimeZone.UTC, dispatcher = {})
  }
}

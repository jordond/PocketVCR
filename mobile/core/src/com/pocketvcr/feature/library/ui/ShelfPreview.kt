package com.pocketvcr.feature.library.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.config.PromoId
import com.pocketvcr.core.domain.config.PromoTag
import com.pocketvcr.core.domain.config.StoreTarget
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.tape.DefaultTapeFrame
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.ShelfOrder
import com.pocketvcr.core.domain.tape.ShelfView
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.wholeVideo
import com.pocketvcr.ui.locals.WindowClass
import com.pocketvcr.ui.theme.Theme
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private class PreviewShelf(
  val content: ShelfContent,
  val tapes: List<Tape> = emptyList(),
  val actionsFor: Tape? = null,
  val missing: Set<TapeId> = emptySet(),
  val asking: Tape? = null,
  val askingOutside: Boolean = false,
  val sticker: TapeId? = null,
  val export: ExportState.Running? = null,
  val guestCount: ShelfModel.GuestCount? = null,
  val gone: Set<PartId> = emptySet(),
  val notAdded: Map<TapeId, Int> = emptyMap(),
  val view: ShelfView = ShelfView.Sleeves,
  val storeButton: StoreButton? = null,
  val flyer: Flyer? = null,
)

private val PreviewFlyer =
  Flyer(
    promo = PromoId("horror-launch"),
    target = StoreTarget.OfPack(Pack.HorrorSleeves),
    tag = PromoTag.New,
    price = DisplayPrice("$1.99"),
    dismissible = true,
    keepAfterTap = false,
  )

/** The store's button on the foot, plain and with "New", and the flyer over each view's tapes. */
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
        flyer = PreviewFlyer,
      )
    }

/** Tapes for the Shelf and Grid views: the first has a long name, the third is missing. */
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
    previewSeveral().let {
      PreviewShelf(ShelfContent.Tapes, tapes = it, gone = setOf(it.first().parts[1].id), view = view)
    },
  )
}

private val PreviewTapeNames = listOf("Beach day", null, "Grandma's 80th", "First steps", null, "School play")

private fun previewTapes(count: Int): List<Tape> =
  List(count) { index ->
    Tape(
      id = TapeId("tape-$index"),
      name = PreviewTapeNames[index % PreviewTapeNames.size],
      parts =
        listOf(
          wholeVideo(
            PartId("part-$index"),
            VideoRef.Kept("tape-$index.mp4"),
            2.minutes * (index + 1) + 34.seconds,
          ),
        ),
      frame = DefaultTapeFrame,
      addedAt = Instant.parse("2026-11-13T16:05:00Z"),
      sleeve = Sleeve.next(index),
      recordedAt = Instant.parse("1994-07-16T15:30:00Z"),
    )
  }

/** A tape of five videos, the last [notReady] of them still being made ready, among tapes of one. */
private fun previewSeveral(notReady: Int = 0): List<Tape> {
  val several =
    previewTapes(1).single().copy(
      id = TapeId("several"),
      name = "Lake weekend",
      parts =
        List(5) { index ->
          wholeVideo(
            PartId("several-$index"),
            VideoRef.Kept("several-$index.mp4"),
            3.minutes,
            ready =
              index < 5 - notReady,
          )
        },
    )
  return listOf(several) + previewTapes(3).drop(1)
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
      PreviewShelf(ShelfContent.Tapes, tapes = previewTapes(5), guestCount = ShelfModel.GuestCount(5, 6)),
      PreviewShelf(ShelfContent.Tapes, tapes = previewTapes(6), guestCount = ShelfModel.GuestCount(6, 6)),
      previewSeveral().let { PreviewShelf(ShelfContent.Tapes, tapes = it) },
      previewSeveral(notReady = 2).let { PreviewShelf(ShelfContent.Tapes, tapes = it) },
      previewSeveral().let { PreviewShelf(ShelfContent.Tapes, tapes = it, gone = setOf(it.first().parts[1].id)) },
      previewSeveral().let { PreviewShelf(ShelfContent.Tapes, tapes = it, notAdded = mapOf(it.first().id to 1)) },
      previewSeveral().let { PreviewShelf(ShelfContent.Tapes, tapes = it, actionsFor = it.first()) },
      PreviewShelf(ShelfContent.Spinner),
      PreviewShelf(ShelfContent.Failed),
    ) + previewViews(ShelfView.Shelf) + previewViews(ShelfView.Grid) + previewStore()
}

@Composable
private fun PreviewScreen(
  shelf: PreviewShelf,
  window: WindowClass,
) {
  Theme(window = window) {
    ShelfScreen(
      content = shelf.content,
      tapes = shelf.tapes,
      summaries =
        shelf.tapes.associate {
          it.id to
            it.summary(
              gone = shelf.gone,
              notAdded = shelf.notAdded[it.id] ?: 0,
            )
        },
      pictures = emptyMap(),
      actionsFor = shelf.actionsFor,
      order = ShelfOrder.RecentlyPlayed,
      view = shelf.view,
      pulled = null,
      missing = shelf.missing,
      asking = shelf.asking,
      askingOutside = shelf.askingOutside,
      sticker = shelf.sticker,
      export = shelf.export,
      arrival = null,
      guestCount = shelf.guestCount,
      full = shelf.guestCount?.let { it.videos >= it.limit } == true,
      storeButton = shelf.storeButton,
      flyer = shelf.flyer,
      zone = TimeZone.UTC,
      dispatcher = {},
    )
  }
}

@Preview
@Composable
private fun ShelfScreenPreview(
  @PreviewParameter(ShelfProvider::class) shelf: PreviewShelf,
) {
  PreviewScreen(shelf, WindowClass())
}

@Preview(widthDp = 820, heightDp = 1180)
@Composable
private fun ShelfScreenMediumPreview(
  @PreviewParameter(ShelfProvider::class) shelf: PreviewShelf,
) {
  PreviewScreen(shelf, WindowClass.of(widthDp = 820f, heightDp = 1180f))
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
private fun ShelfScreenExpandedPreview(
  @PreviewParameter(ShelfProvider::class) shelf: PreviewShelf,
) {
  PreviewScreen(shelf, WindowClass.of(widthDp = 1280f, heightDp = 800f))
}

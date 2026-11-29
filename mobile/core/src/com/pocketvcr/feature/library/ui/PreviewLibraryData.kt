package com.pocketvcr.feature.library.ui

import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.PromoTag
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.tape.DefaultTapeFrame
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.add.LeftOffFacts
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import com.pocketvcr.core.model.tape.shelf.ShelfOrder
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import com.pocketvcr.feature.library.ui.contents.TapeContentsModel
import com.pocketvcr.feature.library.ui.grid.components.LeftOffRows
import com.pocketvcr.feature.library.ui.shelf.PromoFlyer
import com.pocketvcr.feature.library.ui.shelf.components.ShelfTapes
import kotlinx.datetime.TimeZone
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private fun previewTapeNames() = listOf("Beach day", null, "Grandma's 80th", "First steps", null, "School play")

internal fun previewTapes(count: Int): List<Tape> {
  val names = previewTapeNames()
  return List(count) { index ->
    Tape(
      id = TapeId("tape-$index"),
      name = names[index % names.size],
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
}

/**
 * Gives a tape of five videos, the last [notReady] of them still being made ready, first among two
 * tapes of one.
 */
internal fun previewSeveralTapes(notReady: Int = 0): List<Tape> {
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
            ready = index < 5 - notReady,
          )
        },
    )
  return listOf(several) + previewTapes(3).drop(1)
}

internal fun previewFlyer(
  tag: PromoTag = PromoTag.New,
  price: DisplayPrice? = DisplayPrice("$1.99"),
  dismissible: Boolean = true,
) = PromoFlyer(
  promo = PromoId("horror-launch"),
  target = StoreTarget.OfPack(Pack.HorrorSleeves),
  tag = tag,
  price = price,
  dismissible = dismissible,
  keepAfterTap = false,
)

internal fun previewShelfTapes(
  tapes: List<Tape>,
  missing: Set<TapeId> = emptySet(),
  sticker: TapeId? = null,
  flyer: PromoFlyer? = null,
) = ShelfTapes(
  tapes = tapes,
  order = ShelfOrder.RecentlyPlayed,
  summaries = emptyMap(),
  pictures = emptyMap(),
  missing = missing,
  sticker = sticker,
  arrival = null,
  zone = TimeZone.UTC,
  flyer = flyer,
)

internal fun previewLeftOffs() =
  LeftOffRows(
    facts = { LeftOffFacts(3.minutes, Instant.parse("2026-10-03T10:00:00Z")) },
    picture = { _, _ -> null },
  )

internal enum class ContentsSample {
  Several,
  One,
  Full,
  Trimmed,
  Unfit,
  Preparing,
  Failed,
  Uncopied,
  Stopped,
  Gone,
  Limited,
  AllGone,
  Moved,
  GuestFull,
  OverLimit,
}

private fun sampleTapeId() = TapeId("sample")

private class SampleVideo(
  val date: String,
  val seconds: Int,
)

private fun sampleVideos() =
  listOf(
    SampleVideo("2024-07-06T10:00:00Z", 72),
    SampleVideo("2024-07-06T15:00:00Z", 31),
    SampleVideo("2024-07-07T10:00:00Z", 245),
    SampleVideo("2024-07-07T16:00:00Z", 160),
    SampleVideo("2024-07-08T10:00:00Z", 322),
    SampleVideo("2024-07-08T12:00:00Z", 48),
    SampleVideo("2024-07-09T10:00:00Z", 610),
    SampleVideo("2024-07-09T14:00:00Z", 95),
    SampleVideo("2024-07-10T10:00:00Z", 380),
    SampleVideo("2024-07-10T15:00:00Z", 22),
    SampleVideo("2024-07-11T10:00:00Z", 540),
    SampleVideo("2024-07-12T10:00:00Z", 355),
  )

private fun samplePart(
  index: Int,
  ready: Boolean = true,
  from: Duration? = null,
  to: Duration? = null,
) = TapePart(
  id = PartId("part-$index"),
  video = VideoRef.File("sample-$index.mp4"),
  sourceLength = sampleVideos()[index].seconds.seconds,
  from = from,
  to = to,
  recordedAt = Instant.parse(sampleVideos()[index].date),
  ready = ready,
)

private fun sampleTape(parts: List<TapePart>) =
  Tape(
    id = sampleTapeId(),
    name = "Lake weekend",
    parts = parts,
    frame = PictureRatio(4, 3),
    addedAt = Instant.parse("2024-07-13T10:00:00Z"),
    sleeve = Sleeve.Teal,
  )

private const val SampleVideoCount = 5
private const val GuestShelfVideos = 6
private const val OverLimitShelfVideos = 9
private const val UnfitProbed = 62
private const val UnmadeIndex = 3

internal fun contentsState(sample: ContentsSample): TapeContentsModel.State {
  val whole = List(SampleVideoCount) { samplePart(it) }
  val tape =
    when (sample) {
      ContentsSample.One -> {
        sampleTape(whole.take(1))
      }
      ContentsSample.AllGone -> {
        sampleTape(whole.take(3))
      }
      ContentsSample.Full -> {
        sampleTape(List(sampleVideos().size) { samplePart(it) })
      }
      ContentsSample.Trimmed -> {
        sampleTape(
          whole.map {
            if (it.id.value ==
              "part-2"
            ) {
              samplePart(2, from = 20.seconds, to = 32.seconds)
            } else {
              it
            }
          },
        )
      }
      ContentsSample.Unfit -> {
        sampleTape(whole.map { if (it.id.value == "part-2") samplePart(2, from = 10.seconds, to = 50.seconds) else it })
      }
      ContentsSample.Preparing -> {
        sampleTape(whole.mapIndexed { index, part -> if (index >= 3) samplePart(index, ready = false) else part })
      }
      ContentsSample.Uncopied, ContentsSample.Stopped -> {
        sampleTape(whole.map { if (it.id == whole[UnmadeIndex].id) samplePart(UnmadeIndex, ready = false) else it })
      }
      ContentsSample.Failed -> {
        sampleTape(whole.take(4))
      }
      ContentsSample.Moved -> {
        sampleTape(listOf(whole[0], whole[2], whole[1], whole[3], whole[4]))
      }
      else -> {
        sampleTape(whole)
      }
    }
  val gone =
    when (sample) {
      ContentsSample.Gone, ContentsSample.Limited -> setOf(tape.parts[1].id)
      ContentsSample.AllGone -> tape.parts.mapTo(mutableSetOf()) { it.id }
      else -> emptySet()
    }
  val outside = if (sample == ContentsSample.Limited) gone else emptySet()
  val probed = if (sample == ContentsSample.Unfit) mapOf(tape.parts[2].id to UnfitProbed.seconds) else emptyMap()
  val failed = PartId("left-off")
  val preparing =
    when (sample) {
      ContentsSample.Preparing -> {
        listOf(
          PreparingPart(PrepareBatch(1), tape.id, tape.parts[3].id, PrepareProgress.Copying(0.4f)),
          PreparingPart(PrepareBatch(1), tape.id, tape.parts[4].id, PrepareProgress.Waiting),
        )
      }
      ContentsSample.Failed -> {
        listOf(PreparingPart(PrepareBatch(1), tape.id, failed, PrepareProgress.Failed(MediaError.Unknown("sample"))))
      }
      ContentsSample.Uncopied -> {
        listOf(
          PreparingPart(
            PrepareBatch(1),
            tape.id,
            tape.parts[UnmadeIndex].id,
            PrepareProgress.Failed(MediaError.NoSpace),
          ),
        )
      }
      ContentsSample.Stopped -> {
        listOf(PreparingPart(PrepareBatch(1), tape.id, tape.parts[UnmadeIndex].id, PrepareProgress.Stopped))
      }
      else -> {
        emptyList()
      }
    }
  return TapeContentsModel
    .State(
      phase = TapeContentsModel.Phase.Loaded,
      tape = tape,
      gone = gone,
      outside = outside,
      probed = probed,
      preparing = preparing,
      standing =
        if (sample == ContentsSample.GuestFull ||
          sample == ContentsSample.OverLimit
        ) {
          Standing()
        } else {
          Standing(hasCard = true)
        },
      videosOnShelf =
        when (sample) {
          ContentsSample.GuestFull -> GuestShelfVideos
          ContentsSample.OverLimit -> OverLimitShelfVideos
          else -> tape.parts.size
        },
    ).withRows()
}

package com.pocketvcr.feature.library.ui.contents

import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareBatch
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PreparingPart
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.media.MediaError
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** The states of the list from the shelf that the boards draw (`Contents*`), for previews and the kit gallery. */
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

private val SampleTape = TapeId("sample")

private class SampleVideo(
  val date: String,
  val seconds: Int,
)

private val SampleVideos =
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
  sourceLength = SampleVideos[index].seconds.seconds,
  from = from,
  to = to,
  recordedAt = Instant.parse(SampleVideos[index].date),
  ready = ready,
)

private fun sampleTape(parts: List<TapePart>) =
  Tape(
    id = SampleTape,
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

/** The state the model would be in for [sample], worked out by the same functions. */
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
        sampleTape(List(SampleVideos.size) { samplePart(it) })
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
          PreparingPart(PrepareBatch(1), SampleTape, tape.parts[3].id, PrepareProgress.Copying(0.4f)),
          PreparingPart(PrepareBatch(1), SampleTape, tape.parts[4].id, PrepareProgress.Waiting),
        )
      }
      ContentsSample.Failed -> {
        listOf(PreparingPart(PrepareBatch(1), SampleTape, failed, PrepareProgress.Failed(MediaError.Unknown("sample"))))
      }
      ContentsSample.Uncopied -> {
        listOf(
          PreparingPart(
            PrepareBatch(1),
            SampleTape,
            tape.parts[UnmadeIndex].id,
            PrepareProgress.Failed(MediaError.NoSpace),
          ),
        )
      }
      ContentsSample.Stopped -> {
        listOf(PreparingPart(PrepareBatch(1), SampleTape, tape.parts[UnmadeIndex].id, PrepareProgress.Stopped))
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

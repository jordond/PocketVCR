package com.pocketvcr.feature.export.ui

import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.OwnText
import com.pocketvcr.core.model.export.OwnTitle
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.tape.DefaultTapeFrame
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import com.pocketvcr.core.platform.share.StoryLimit
import kotlinx.datetime.LocalDateTime
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private const val PreviewOwnAspect = 16f / 9f

internal fun previewChoices(): ExportChoices =
  ExportChoices(PictureShape.Widescreen, ExportQuality.P1080, TextChoice.PlayAndCounter, bytes = 412_000_000L)

internal fun previewOptions(
  enoughSpace: Boolean? = true,
  anotherTapeExporting: Boolean = false,
  locked: Set<ExportQuality> = emptySet(),
  contents: ExportContents? = null,
  offered: List<ExportQuality> = if (locked.isEmpty()) ExportQuality.UpTo1080 else ExportQuality.entries,
  shape: PictureShape = PictureShape.Original,
  leader: Boolean = true,
  text: TextChoice = TextChoice.PlayAndCounter,
): ExportStep.Options {
  val quality = if (locked.isEmpty()) offered.last() else ExportQuality.P1080
  val aspect = shape.crop?.aspect ?: PreviewOwnAspect
  return ExportStep.Options(
    quality = quality,
    shape = shape,
    aspect = aspect,
    own = PreviewOwnAspect,
    output = outputSize(quality, aspect),
    length = 42.minutes,
    offered = offered,
    locked = locked,
    askAboutWatermark = locked.isNotEmpty(),
    text = text,
    lockedTexts = if (locked.isEmpty()) emptySet() else setOf(TextChoice.Own),
    ownText = OwnText(title = "SUMMER '94", at = LocalDateTime(1994, 6, 14, 15, 32)),
    ownCapacity = OwnTitle.capacity(aspect),
    preview = null,
    estimateBytes = 412_000_000L,
    enoughSpace = enoughSpace,
    anotherTapeExporting = anotherTapeExporting,
    contents = contents,
    leader = leader,
  )
}

internal fun previewDone(
  offer: CopyOffer? = null,
  shape: PictureShape = PictureShape.Widescreen,
  saved: Boolean = false,
  storyLimit: StoryLimit? = null,
): ExportStep.Done =
  ExportStep.Done(
    output = VideoRef.File("summer-1994.mp4"),
    name = "summer-1994",
    choices = previewChoices().copy(shape = shape),
    offer = offer,
    aspect = shape.crop?.aspect ?: PreviewOwnAspect,
    length = 42.minutes,
    saved = saved,
    storyLimit = storyLimit,
  )

internal fun previewTape(): Tape =
  Tape(
    id = TapeId("preview"),
    name = "Summer at the lake, 1994",
    parts = listOf(wholeVideo(PartId("part"), VideoRef.File("summer-1994.mov"), 42.minutes)),
    frame = DefaultTapeFrame,
    addedAt = Instant.fromEpochSeconds(775_000_000L),
    sleeve = Sleeve.Teal,
  )

package com.pocketvcr.feature.export.ui

import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.tape.DefaultTapeFrame
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal fun previewChoices(): ExportChoices =
  ExportChoices(ExportQuality.P1080, TextChoice.PlayAndCounter, bytes = 412_000_000L)

internal fun previewOptions(
  enoughSpace: Boolean? = true,
  anotherTapeExporting: Boolean = false,
  locked: Set<ExportQuality> = emptySet(),
  contents: ExportContents? = null,
  offered: List<ExportQuality> = ExportQuality.entries,
): ExportStep.Options =
  ExportStep.Options(
    quality = if (locked.isEmpty()) offered.last() else ExportQuality.P720,
    shape = PictureShape.Original,
    offered = offered,
    locked = locked,
    askAboutWatermark = locked.isNotEmpty(),
    text = TextChoice.PlayAndCounter,
    preview = null,
    estimateBytes = 412_000_000L,
    enoughSpace = enoughSpace,
    anotherTapeExporting = anotherTapeExporting,
    contents = contents,
  )

internal fun previewDone(offer: CopyOffer? = null): ExportStep.Done =
  ExportStep.Done(
    output = VideoRef.File("summer-1994.mp4"),
    name = "summer-1994",
    choices = previewChoices(),
    offer = offer,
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

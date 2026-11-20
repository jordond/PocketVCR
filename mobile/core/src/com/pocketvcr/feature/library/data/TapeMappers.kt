package com.pocketvcr.feature.library.data

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.DefaultTapeFrame
import com.pocketvcr.core.domain.tape.FrameGrid
import com.pocketvcr.core.domain.tape.LabelSource
import com.pocketvcr.core.domain.tape.LabelSticker
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.feature.library.data.db.TapeEntity
import com.pocketvcr.feature.library.data.db.TapePartEntity
import com.pocketvcr.feature.library.data.db.TapeWithParts
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/**
 * Defaults are written out, so a tape keeps the look it was given when a later version changes
 * what a new tape starts with.
 */
private val StoredJson =
  Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

internal fun VideoRef.toJson(): String = StoredJson.encodeToString(VideoRef.serializer(), this)

internal fun VhsLook.toJson(): String = StoredJson.encodeToString(VhsLook.serializer(), this)

internal fun Tape.toEntity(): TapeEntity =
  TapeEntity(
    id = id.value,
    name = name,
    frame = frame.toStored(),
    addedAt = addedAt.toEpochMilliseconds(),
    look = look?.toJson(),
    lastPlayedAt = lastPlayedAt?.toEpochMilliseconds(),
    sleeve = sleeve.name,
    recordedAt = recordedAt?.toEpochMilliseconds(),
    sleeveStyle = sleeveStyle.name,
    stickers = stickers.toStored(),
    labelPart = labelSource?.part?.value,
    labelFromMs = labelSource?.from?.inWholeMilliseconds,
    frameProvisional = frameProvisional,
  )

internal fun Tape.toPartEntities(): List<TapePartEntity> =
  parts.mapIndexed { position, part -> part.toEntity(id, position) }

internal fun TapePart.toEntity(
  tape: TapeId,
  position: Int,
): TapePartEntity =
  TapePartEntity(
    id = id.value,
    tapeId = tape.value,
    position = position,
    video = video.toJson(),
    sourceLengthMillis = sourceLength.inWholeMilliseconds,
    fromMillis = from?.inWholeMilliseconds,
    toMillis = to?.inWholeMilliseconds,
    recordedAt = recordedAt?.toEpochMilliseconds(),
    ready = ready,
    widthPx = displaySize?.width,
    heightPx = displaySize?.height,
    cropAt = cropAt,
  )

private const val RatioSeparator = ":"

internal fun PictureRatio.toStored(): String = "$width$RatioSeparator$height"

/** A frame that cannot be read back is the television's shape, so the tape stays on the shelf. */
private fun storedFrame(stored: String): PictureRatio {
  val sides = stored.split(RatioSeparator).map { it.toIntOrNull() }
  val width = sides.getOrNull(0)
  val height = sides.getOrNull(1)
  return if (sides.size == 2 && width != null && height != null && width > 0 && height > 0) {
    PictureRatio(width, height)
  } else {
    DefaultTapeFrame
  }
}

private const val StickerSeparator = ","

internal fun List<LabelSticker>.toStored(): String? =
  takeIf { it.isNotEmpty() }?.joinToString(StickerSeparator) { it.name }

/** A name that is no longer a sticker is left out, and the rest are kept. */
private fun stickersOf(stored: String?): List<LabelSticker> =
  stored
    .orEmpty()
    .split(StickerSeparator)
    .mapNotNull { name -> LabelSticker.entries.firstOrNull { it.name == name } }
    .take(LabelSticker.MostOnATape)

/** Null for a tape with no part that can be read back, which is left out of the shelf and not thrown. */
internal fun TapeWithParts.toTape(): Tape? {
  val parts = parts.sortedBy { it.position }.mapNotNull { it.toPart() }
  if (parts.isEmpty()) return null
  return Tape(
    id = TapeId(tape.id),
    name = tape.name,
    parts = parts,
    frame = storedFrame(tape.frame),
    addedAt = Instant.fromEpochMilliseconds(tape.addedAt),
    sleeve =
      tape.sleeve?.let { stored -> Sleeve.entries.firstOrNull { it.name == stored } }
        ?: Sleeve.stableFor(TapeId(tape.id)),
    recordedAt = tape.recordedAt?.let(Instant::fromEpochMilliseconds),
    look = tape.look?.let(::decodeLook),
    lastPlayedAt = tape.lastPlayedAt?.let(Instant::fromEpochMilliseconds),
    sleeveStyle =
      tape.sleeveStyle?.let { stored -> SleeveStyle.entries.firstOrNull { it.name == stored } } ?: SleeveStyle.Plain,
    stickers = stickersOf(tape.stickers),
    labelSource =
      if (tape.labelPart != null && tape.labelFromMs != null) {
        LabelSource(PartId(tape.labelPart), tape.labelFromMs.milliseconds)
      } else {
        null
      },
    frameProvisional = tape.frameProvisional,
  )
}

/** Null for a row whose video cannot be read back, which drops that part and not the tape. */
internal fun TapePartEntity.toPart(): TapePart? {
  val video =
    try {
      StoredJson.decodeFromString(VideoRef.serializer(), video)
    } catch (_: SerializationException) {
      return null
    }
  return TapePart(
    id = PartId(id),
    video = video,
    sourceLength = sourceLengthMillis.milliseconds,
    from = fromMillis?.milliseconds?.let(FrameGrid::snap),
    to = toMillis?.milliseconds?.let(FrameGrid::snap),
    recordedAt = recordedAt?.let(Instant::fromEpochMilliseconds),
    ready = ready,
    displaySize = if (widthPx != null && heightPx != null) IntSize(widthPx, heightPx) else null,
    cropAt = cropAt.coerceIn(0f, 1f),
  )
}

/** Null when the stored look no longer decodes or no longer passes [VhsLook]'s checks. */
private fun decodeLook(json: String): VhsLook? =
  try {
    StoredJson.decodeFromString(VhsLook.serializer(), json)
  } catch (_: SerializationException) {
    null
  } catch (_: IllegalArgumentException) {
    null
  }

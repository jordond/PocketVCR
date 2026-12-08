package com.pocketvcr.core.data.tape

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.data.tape.db.TapeEntity
import com.pocketvcr.core.data.tape.db.TapePartEntity
import com.pocketvcr.core.data.tape.db.TapeWithParts
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.DefaultTapeFrame
import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.LabelOrigin
import com.pocketvcr.core.model.tape.MostZoom
import com.pocketvcr.core.model.tape.NoZoom
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

// Defaults are written out, so a tape keeps the look it was given when a later version changes what a
// new tape starts with.
private val ColumnJson =
  Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

internal fun VideoRef.toJson(): String = ColumnJson.encodeToString(VideoRef.serializer(), this)

internal fun VhsLook.toJson(): String = ColumnJson.encodeToString(VhsLook.serializer(), this)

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
    tapeCase = case.name,
    stickers = stickers.toStored(),
    labelPart = labelOrigin?.part?.value,
    labelFromMs = labelOrigin?.from?.inWholeMilliseconds,
    frameProvisional = frameProvisional,
    labelTurns = labelOrigin?.turn?.quarters ?: 0,
    labelMirrored = labelOrigin?.turn?.mirrored ?: false,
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
    turns = turn.quarters,
    mirrored = turn.mirrored,
    zoom = zoom,
    cropAcross = cropAcross,
  )

private const val RatioSeparator = ":"

internal fun PictureRatio.toStored(): String = "$width$RatioSeparator$height"

// A frame that cannot be read back is the television's shape, so the tape stays on the shelf.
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

private fun stickersOf(stored: String?): List<LabelSticker> =
  stored
    .orEmpty()
    .split(StickerSeparator)
    .mapNotNull { name -> LabelSticker.entries.firstOrNull { it.name == name } }
    .take(LabelSticker.MostOnATape)

/**
 * Gives null, and does not throw, for a tape with no part that can be read back, so it is left out of
 * the shelf.
 */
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
    case = tape.tapeCase?.let { stored -> TapeCase.entries.firstOrNull { it.name == stored } } ?: TapeCase.Sleeve,
    stickers = stickersOf(tape.stickers),
    labelOrigin =
      if (tape.labelPart != null && tape.labelFromMs != null) {
        LabelOrigin(
          PartId(tape.labelPart),
          tape.labelFromMs.milliseconds,
          PictureTurn.stored(tape.labelTurns, tape.labelMirrored),
        )
      } else {
        null
      },
    frameProvisional = tape.frameProvisional,
  )
}

/**
 * Gives null for a row whose video cannot be read back, which drops that part and not the tape.
 */
internal fun TapePartEntity.toPart(): TapePart? {
  val video =
    try {
      ColumnJson.decodeFromString(VideoRef.serializer(), video)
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
    turn = PictureTurn.stored(turns, mirrored),
    // A zoom that is not a number is taken as none.
    zoom = zoom.takeUnless { it.isNaN() }?.coerceIn(NoZoom, MostZoom) ?: NoZoom,
    cropAcross = cropAcross.coerceIn(0f, 1f),
  )
}

internal fun decodeLook(json: String): VhsLook? =
  try {
    ColumnJson.decodeFromString(VhsLook.serializer(), json)
  } catch (_: SerializationException) {
    null
  } catch (_: IllegalArgumentException) {
    null
  }

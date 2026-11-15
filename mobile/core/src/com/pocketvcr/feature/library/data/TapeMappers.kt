package com.pocketvcr.feature.library.data

import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.LabelSticker
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.feature.library.data.db.TapeEntity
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
    video = video.toJson(),
    durationMillis = duration.inWholeMilliseconds,
    addedAt = addedAt.toEpochMilliseconds(),
    look = look?.toJson(),
    lastPlayedAt = lastPlayedAt?.toEpochMilliseconds(),
    sleeve = sleeve.name,
    recordedAt = recordedAt?.toEpochMilliseconds(),
    sleeveStyle = sleeveStyle.name,
    stickers = stickers.toStored(),
  )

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

/** Null for a row whose video cannot be read back, which is left out of the shelf and not thrown. */
internal fun TapeEntity.toTape(): Tape? {
  val video =
    try {
      StoredJson.decodeFromString(VideoRef.serializer(), video)
    } catch (_: SerializationException) {
      return null
    }
  return Tape(
    id = TapeId(id),
    name = name,
    video = video,
    duration = durationMillis.milliseconds,
    addedAt = Instant.fromEpochMilliseconds(addedAt),
    sleeve = sleeve?.let { stored -> Sleeve.entries.firstOrNull { it.name == stored } } ?: Sleeve.stableFor(TapeId(id)),
    recordedAt = recordedAt?.let(Instant::fromEpochMilliseconds),
    look = look?.let(::decodeLook),
    lastPlayedAt = lastPlayedAt?.let(Instant::fromEpochMilliseconds),
    sleeveStyle =
      sleeveStyle?.let { stored -> SleeveStyle.entries.firstOrNull { it.name == stored } } ?: SleeveStyle.Plain,
    stickers = stickersOf(stickers),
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

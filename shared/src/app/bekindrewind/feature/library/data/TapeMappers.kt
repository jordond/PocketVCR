package app.bekindrewind.feature.library.data

import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.Sleeve
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.feature.library.data.db.TapeEntity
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
    ejectedRewound = ejectedRewound,
    sleeve = sleeve.name,
    recordedAt = recordedAt?.toEpochMilliseconds(),
  )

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
    ejectedRewound = ejectedRewound,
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

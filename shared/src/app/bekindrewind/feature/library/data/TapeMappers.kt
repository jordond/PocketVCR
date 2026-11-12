package app.bekindrewind.feature.library.data

import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.feature.library.data.db.TapeEntity
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

private val VideoJson = Json { ignoreUnknownKeys = true }

internal fun Tape.toEntity(): TapeEntity =
  TapeEntity(
    id = id.value,
    name = name,
    video = VideoJson.encodeToString(VideoRef.serializer(), video),
    durationMillis = duration.inWholeMilliseconds,
    addedAt = addedAt.toEpochMilliseconds(),
  )

/** Null for a row whose video cannot be read back, which is left out of the shelf and not thrown. */
internal fun TapeEntity.toTape(): Tape? {
  val video =
    try {
      VideoJson.decodeFromString(VideoRef.serializer(), video)
    } catch (_: SerializationException) {
      return null
    }
  return Tape(
    id = TapeId(id),
    name = name,
    video = video,
    duration = durationMillis.milliseconds,
    addedAt = Instant.fromEpochMilliseconds(addedAt),
  )
}

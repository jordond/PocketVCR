package app.bekindrewind.core.domain.tape

import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline
import kotlin.time.Duration
import kotlin.time.Instant

@JvmInline
value class TapeId(
  val value: String,
)

/** A video the user has put on the shelf. */
@Immutable
data class Tape(
  val id: TapeId,
  /** The name the user gave it. A tape without one is known by its date. */
  val name: String?,
  val video: VideoRef,
  val duration: Duration,
  val addedAt: Instant,
)

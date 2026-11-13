package app.bekindrewind.core.domain.tape

import app.bekindrewind.core.domain.look.VhsLook
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** A shelf in memory. Each tape is added a second after the one before it. */
class FakeTapeRepository(
  private val start: Instant = Instant.fromEpochMilliseconds(1_700_000_000_000),
) : TapeRepository {
  private val stored = MutableStateFlow(emptyList<Tape>())
  private var added = 0

  /** When set, reading the shelf fails with it. */
  var failure: Throwable? = null

  val current: List<Tape>
    get() = stored.value

  override val tapes: Flow<List<Tape>> =
    stored.map { tapes ->
      failure?.let { throw it }
      tapes.sortedByDescending { it.addedAt }
    }

  override fun tape(id: TapeId): Flow<Tape?> = stored.map { tapes -> tapes.firstOrNull { it.id == id } }

  override suspend fun add(
    video: VideoRef,
    duration: Duration,
    recordedAt: Instant?,
  ): Tape {
    if (video !is VideoRef.Kept) stored.value.firstOrNull { it.video == video }?.let { return it }
    val tape =
      Tape(
        TapeId("tape-$added"),
        name = null,
        video = video,
        duration = duration,
        addedAt =
          start + added.seconds,
        sleeve = Sleeve.next(stored.value.size),
        recordedAt = recordedAt,
      )
    added++
    stored.update { it + tape }
    return tape
  }

  suspend fun rename(
    id: TapeId,
    name: String?,
  ) = change(id) { it.copy(name = name) }

  override suspend fun relabel(
    id: TapeId,
    name: String?,
    sleeve: Sleeve,
  ) {
    relabelFailure?.let { throw it }
    change(id) { it.copy(name = name, sleeve = sleeve) }
  }

  /** When set, [relabel] fails with it. */
  var relabelFailure: Throwable? = null

  override suspend fun setRecordedAt(
    id: TapeId,
    recordedAt: Instant,
  ) = change(id) { it.copy(recordedAt = recordedAt) }

  override suspend fun setLook(
    id: TapeId,
    look: VhsLook,
  ) = change(id) { it.copy(look = look) }

  /** The time [markPlayed] stamps. */
  var now: Instant = start

  override suspend fun markPlayed(id: TapeId) = change(id) { it.copy(lastPlayedAt = now, ejectedRewound = false) }

  override suspend fun markEjected(
    id: TapeId,
    rewound: Boolean,
  ) = change(id) { it.copy(ejectedRewound = rewound) }

  private fun change(
    id: TapeId,
    transform: (Tape) -> Tape,
  ) = stored.update { tapes -> tapes.map { if (it.id == id) transform(it) else it } }

  override suspend fun remove(id: TapeId) = stored.update { tapes -> tapes.filterNot { it.id == id } }

  override suspend fun restore(tape: Tape) =
    stored.update { tapes ->
      if (tape.video !is VideoRef.Kept && tapes.any { it.video == tape.video }) tapes else tapes + tape
    }

  val discarded = mutableListOf<Tape>()
  var sweeps = 0

  override suspend fun discard(tape: Tape) {
    discarded += tape
  }

  override suspend fun sweep() {
    sweeps++
  }

  override suspend fun clear() {
    stored.value = emptyList()
    sweeps++
  }
}

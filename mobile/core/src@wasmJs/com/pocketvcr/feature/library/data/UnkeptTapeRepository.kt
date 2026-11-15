package com.pocketvcr.feature.library.data

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.LabelSticker
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoRef
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * The shelf on web, which keeps nothing: a picked video is an object URL that does not
 * outlive the page, so the shelf is always empty and the one tape in the deck lives here.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class UnkeptTapeRepository : TapeRepository {
  private val deck = MutableStateFlow<Tape?>(null)

  override val tapes: Flow<List<Tape>> = flowOf(emptyList())

  override fun tape(id: TapeId): Flow<Tape?> = deck.map { tape -> tape?.takeIf { it.id == id } }

  override suspend fun add(
    video: VideoRef,
    duration: Duration,
    recordedAt: Instant?,
  ): Tape = newTape(video, duration, Clock.System, Sleeve.next(0), recordedAt).also { deck.value = it }

  override suspend fun relabel(
    id: TapeId,
    name: String?,
    sleeve: Sleeve,
    style: SleeveStyle,
    stickers: List<LabelSticker>,
  ) = change(id) { it.copy(name = name, sleeve = sleeve, sleeveStyle = style, stickers = stickers) }

  override suspend fun setRecordedAt(
    id: TapeId,
    recordedAt: Instant,
  ) = change(id) { it.copy(recordedAt = recordedAt) }

  override suspend fun setLook(
    id: TapeId,
    look: VhsLook,
  ) = change(id) { it.copy(look = look) }

  override suspend fun markPlayed(id: TapeId) = change(id) { it.copy(lastPlayedAt = Clock.System.now()) }

  override suspend fun remove(id: TapeId) = Unit

  override suspend fun restore(tape: Tape) = Unit

  override suspend fun discard(tape: Tape) = Unit

  override suspend fun sweep() = Unit

  override suspend fun clear() = deck.update { null }

  private fun change(
    id: TapeId,
    transform: (Tape) -> Tape,
  ) = deck.update { tape -> if (tape?.id == id) transform(tape) else tape }
}

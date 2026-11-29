package com.pocketvcr.core.domain.deck

import com.pocketvcr.core.model.deck.DeckButton
import com.pocketvcr.core.model.deck.DeckEvent
import com.pocketvcr.core.model.deck.DeckPhase
import com.pocketvcr.core.model.deck.DeckState
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.marks
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.play.PlayedFile
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration

/**
 * Changes mode only when a test says so, with [become] and [emit].
 */
internal class FakeDeck : Deck {
  sealed interface Call {
    data class Pressed(
      val button: DeckButton,
    ) : Call

    data class HeldSearch(
      val held: Boolean,
    ) : Call

    data object ReleasedSearch : Call

    data object StoodBy : Call

    data object EndedStandBy : Call

    data class IndexedTo(
      val part: Int,
    ) : Call
  }

  private val mutableState = MutableStateFlow(DeckState())
  private val mutableEvents = MutableSharedFlow<DeckEvent>(extraBufferCapacity = EventBuffer)

  var insertError: MediaError? = null
  val inserted = mutableListOf<VideoRef>()
  val insertedParts = mutableListOf<TapePart>()
  val insertedFiles = mutableListOf<PlayedFile>()

  var inserts = 0
    private set
  val startedAt = mutableListOf<Int>()

  var heldPlay = false
    private set
  var frame: PictureRatio? = null
    private set
  val calls = mutableListOf<Call>()
  var look: VhsLook? = null
    private set
  val crops = mutableMapOf<PartId, Float>()

  val screenCrops = mutableListOf<PictureRatio?>()
  val screenCrop: PictureRatio?
    get() = screenCrops.lastOrNull()

  override val state: StateFlow<DeckState> = mutableState
  override val events: Flow<DeckEvent> = mutableEvents

  override suspend fun insert(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    look: VhsLook,
    startAt: Int,
    holdPlay: Boolean,
  ): MediaError? {
    insertError?.let { return it }
    heldPlay = holdPlay
    inserts++
    startedAt += startAt
    inserted += parts.map { it.part.video }
    insertedParts += parts.map { it.part }
    insertedFiles += parts.map { it.file }
    this.frame = frame
    this.look = look
    val marks = parts.map { it.part }.marks()
    mutableState.value =
      DeckState(transport = Transport.Stopped, counter = marks.getOrElse(startAt) { Duration.ZERO }, marks = marks)
    return null
  }

  override fun play() = press(DeckButton.Play)

  override fun pause() = press(DeckButton.Pause)

  override fun stop() = press(DeckButton.Stop)

  override fun standBy() {
    calls += Call.StoodBy
  }

  override fun endStandBy() {
    calls += Call.EndedStandBy
  }

  override fun fastForward() = press(DeckButton.FastForward)

  override fun rewind() = press(DeckButton.Rewind)

  override fun indexForward() = press(DeckButton.IndexForward)

  override fun indexBack() = press(DeckButton.IndexBack)

  override fun index(to: Int) {
    calls += Call.IndexedTo(to)
  }

  override fun holdSearch(held: Boolean) {
    calls += Call.HeldSearch(held)
  }

  override fun releaseSearch() {
    calls += Call.ReleasedSearch
  }

  override fun setLook(look: VhsLook) {
    this.look = look
  }

  override fun setCropAt(
    part: PartId,
    at: Float,
  ) {
    crops += part to at
  }

  override fun setScreenCrop(ratio: PictureRatio?) {
    screenCrops += ratio
  }

  override suspend fun eject() {
    calls += Call.Pressed(DeckButton.Eject)
    mutableState.value = DeckState()
  }

  fun become(
    transport: Transport,
    pending: DeckButton? = null,
    phase: DeckPhase? = null,
  ) = mutableState.update { it.copy(transport = transport, pending = pending, phase = phase) }

  fun update(block: (DeckState) -> DeckState) = mutableState.update(block)

  fun emit(event: DeckEvent) {
    mutableEvents.tryEmit(event)
  }

  private fun press(button: DeckButton) {
    calls += Call.Pressed(button)
  }

  private companion object {
    const val EventBuffer = 16
  }
}

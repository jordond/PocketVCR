package app.bekindrewind.core.domain.deck

import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.MediaError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * A deck with no mechanism. It records what was asked of it in [calls] and changes mode only
 * when a test says so, with [become] and [emit].
 */
class FakeDeck : Deck {
  sealed interface Call {
    data class Pressed(
      val button: DeckButton,
    ) : Call

    data class HeldSearch(
      val held: Boolean,
    ) : Call

    data object ReleasedSearch : Call
  }

  private val mutableState = MutableStateFlow(DeckState())
  private val mutableEvents = MutableSharedFlow<DeckEvent>(extraBufferCapacity = EventBuffer)

  var insertError: MediaError? = null
  val inserted = mutableListOf<VideoRef>()
  val calls = mutableListOf<Call>()
  var look: VhsLook? = null
    private set

  override val state: StateFlow<DeckState> = mutableState
  override val events: Flow<DeckEvent> = mutableEvents

  override suspend fun insert(
    video: VideoRef,
    look: VhsLook,
  ): MediaError? {
    insertError?.let { return it }
    inserted += video
    this.look = look
    mutableState.value = DeckState(transport = Transport.Stopped)
    return null
  }

  override fun play() = press(DeckButton.Play)

  override fun pause() = press(DeckButton.Pause)

  override fun stop() = press(DeckButton.Stop)

  override fun fastForward() = press(DeckButton.FastForward)

  override fun rewind() = press(DeckButton.Rewind)

  override fun holdSearch(held: Boolean) {
    calls += Call.HeldSearch(held)
  }

  override fun releaseSearch() {
    calls += Call.ReleasedSearch
  }

  override fun setLook(look: VhsLook) {
    this.look = look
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

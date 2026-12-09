package com.pocketvcr.core.domain.deck.transport

import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.model.deck.DeckButton
import com.pocketvcr.core.model.deck.DeckDirection
import com.pocketvcr.core.model.deck.DeckEvent
import com.pocketvcr.core.model.deck.DeckPhase
import com.pocketvcr.core.model.deck.DeckSettings
import com.pocketvcr.core.model.deck.DeckState
import com.pocketvcr.core.model.deck.DeckTimings
import com.pocketvcr.core.model.deck.ServoSettle
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.platform.media.TapeEdge
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private const val EventBuffer = 32

// Maximum distance between the counter and an end of the tape for a report that picture search hit
// that end to be believed.
private val EdgeTolerance = 2.seconds

/**
 * Owns the transport from one coroutine that takes a button, a player event or a timer, one at a time. A transition
 * is a `delay` inside that coroutine, which makes it uninterruptible: whatever arrives meanwhile waits in a channel.
 */
internal class DefaultDeck(
  private val player: TapePlayer,
  private val scope: CoroutineScope,
  private val timeSource: TimeSource.WithComparableMarks,
  private val timings: DeckTimings = DeckTimings(),
  private val settings: () -> DeckSettings = { DeckSettings() },
) : Deck {
  private val mutableState = MutableStateFlow(DeckState())
  private val mutableEvents = MutableSharedFlow<DeckEvent>(extraBufferCapacity = EventBuffer)
  private val commands = Channel<DeckCommand>(Channel.UNLIMITED)
  private val playerEvents = Channel<TapePlayerEvent>(Channel.UNLIMITED)
  private var pausedAt: ComparableTimeMark? = null

  /**
   * Outlasts the stand-by command, so a tape that loads meanwhile does not play. A stand-by ended before its command
   * was reached is not carried out.
   */
  private var standingBy = false
  private val settle = DeckSettle(mutableState, timeSource)
  private val winder =
    DeckWinder(player, mutableState, timeSource, timings, { to, index -> become(to, indexTarget = index) }, ::emit)
  private val search = DeckSearch(player, mutableState, settle, timings, { become(it) }, ::emit)
  private val mechanism =
    DeckMechanism(player, scope, mutableState, timings, winder, { to, phase -> become(to, phase) }, ::emit)
  private val indexer = DeckIndexer(winder, mutableState, timings, ::releaseTape)

  // Only the newest look matters, so a dragged slider does not queue one change per step.
  private val looks = MutableStateFlow<VhsLook?>(null)

  private val crops = MutableStateFlow<Map<PartId, Float>>(emptyMap())

  // The tube's ratio while ZOOM is on. Only the newest matters, and it outlasts the tape.
  private val screenCrops = MutableStateFlow<PictureRatio?>(null)

  override val state: StateFlow<DeckState> = mutableState.asStateFlow()
  override val events: Flow<DeckEvent> = mutableEvents.asSharedFlow()

  private val transport: Transport
    get() = mutableState.value.transport

  init {
    scope.launch { player.events.collect(playerEvents::send) }
    scope.launch {
      player.position(timings.counterTick).collect { position ->
        mutableState.update { if (it.transport.showsPicture) it.copy(counter = position) else it }
      }
    }
    scope.launch { looks.filterNotNull().collect { player.setLook(it) } }
    scope.launch { crops.filter { it.isNotEmpty() }.collect { player.setCrops(it) } }
    scope.launch { screenCrops.collect { player.setScreenCrop(it) } }
    scope.launch { run() }
  }

  override suspend fun insert(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    look: VhsLook,
    startAt: Int,
    holdPlay: Boolean,
  ): MediaError? {
    val done = CompletableDeferred<MediaError?>()
    commands.send(DeckCommand.Insert(parts, frame, look, startAt, done, holdPlay))
    return done.await()
  }

  override fun play() = press(DeckButton.Play, DeckCommand.Play)

  override fun pause() = press(DeckButton.Pause, DeckCommand.Pause)

  override fun stop() = press(DeckButton.Stop, DeckCommand.Stop)

  override fun standBy() {
    standingBy = true
    commands.trySend(DeckCommand.StandBy)
  }

  override fun endStandBy() {
    standingBy = false
  }

  override fun fastForward() = press(DeckButton.FastForward, DeckCommand.Shuttle(DeckDirection.Forward))

  override fun rewind() = press(DeckButton.Rewind, DeckCommand.Shuttle(DeckDirection.Backward))

  override fun indexForward() = press(DeckButton.IndexForward, DeckCommand.Index(IndexRequest.Forward))

  override fun indexBack() = press(DeckButton.IndexBack, DeckCommand.Index(IndexRequest.Back))

  override fun index(to: Int) {
    standingBy = false
    commands.trySend(DeckCommand.Index(IndexRequest.To(to)))
  }

  override fun holdSearch(held: Boolean) {
    commands.trySend(DeckCommand.HoldSearch(held))
  }

  override fun releaseSearch() {
    commands.trySend(DeckCommand.ReleaseSearch)
  }

  override fun setLook(look: VhsLook) {
    looks.value = look
  }

  override fun setCropAt(
    part: PartId,
    at: Float,
  ) = crops.update { it + (part to at) }

  override fun setScreenCrop(ratio: PictureRatio?) {
    screenCrops.value = ratio
  }

  override suspend fun eject() {
    val done = CompletableDeferred<Unit>()
    standingBy = false
    mutableState.update { it.copy(pending = DeckButton.Eject) }
    commands.send(DeckCommand.Eject(done))
    done.await()
  }

  private fun press(
    button: DeckButton,
    command: DeckCommand,
  ) {
    standingBy = false
    mutableState.update { it.copy(pending = button) }
    commands.trySend(command)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  private suspend fun run() {
    while (true) {
      val timeout = idleTimeout()
      val input =
        select {
          commands.onReceive { DeckInput.Do(lastOf(it)) }
          playerEvents.onReceive { DeckInput.Player(it) }
          if (timeout != null) onTimeout(timeout) { DeckInput.Tick }
        }
      when (input) {
        is DeckInput.Do -> input.commands.forEach { handle(it) }
        is DeckInput.Player -> handle(input.event)
        DeckInput.Tick -> tick()
      }
    }
  }

  /**
   * Takes out a stand-by that has ended since it was asked for before the last button is chosen, so it does not win
   * over a button pressed before it and then do nothing.
   */
  private fun lastOf(first: DeckCommand): List<DeckCommand> =
    buildList {
      add(first)
      while (true) add(commands.tryReceive().getOrNull() ?: break)
    }.filterNot { it == DeckCommand.StandBy && !standingBy }.lastWins()

  private fun idleTimeout(): Duration? =
    listOfNotNull(
      if (transport.winding) timings.windTick else null,
      if (transport == Transport.Paused) pausedAt?.let(::untilPauseTimeout) else null,
      settle.untilDue(),
    ).minOrNull()

  private fun untilPauseTimeout(since: ComparableTimeMark): Duration =
    (timings.pauseTimeout - since.elapsedNow()).coerceAtLeast(Duration.ZERO)

  private suspend fun handle(command: DeckCommand) {
    if (command.isButton) mutableState.update { it.copy(pending = null) }
    when (command) {
      is DeckCommand.Insert -> {
        if (mechanism.insert(command) && !command.holdPlay && mayAutoPlay()) startPlay()
      }
      DeckCommand.Play -> {
        when (transport) {
          Transport.Stopped -> {
            startPlay()
          }
          Transport.Paused -> {
            if (atEnd()) rewindThenPlay() else resume()
          }
          Transport.Cue, Transport.Review -> {
            search.leave()
          }
          Transport.Rewind -> {
            if (winder.after == AfterWind.AutoRewind) {
              winder.after = AfterWind.Play
            } else {
              endWind(reachedEdge = false)
              startPlay()
            }
          }
          Transport.FastForward -> {
            endWind(reachedEdge = false)
            startPlay()
          }
          else -> {}
        }
      }
      DeckCommand.Pause -> {
        when (transport) {
          Transport.Playing -> pauseTape(leavingSearch = false)
          Transport.Cue, Transport.Review -> pauseTape(leavingSearch = true)
          Transport.Paused -> resume()
          else -> Unit
        }
      }
      DeckCommand.Stop -> {
        when {
          transport.showsPicture -> stopTape()
          transport.winding -> endWind(reachedEdge = false)
          else -> Unit
        }
      }
      DeckCommand.StandBy -> {
        when {
          !standingBy -> Unit
          transport == Transport.Playing -> pauseTape(leavingSearch = false)
          transport.searching -> pauseTape(leavingSearch = true)
          transport.winding -> winder.rest()
          else -> Unit
        }
      }
      is DeckCommand.Shuttle -> {
        shuttle(command.direction)
      }
      is DeckCommand.Index -> {
        indexer.request(command.request, transport)
      }
      is DeckCommand.HoldSearch -> {
        if (transport.searching) search.hold(command.held)
      }
      DeckCommand.ReleaseSearch -> {
        if (transport.searching) search.leave()
      }
      is DeckCommand.Eject -> {
        when {
          transport.showsPicture -> releaseTape()
          transport.winding -> endWind(reachedEdge = false, rests = false)
        }
        mechanism.eject(command)
      }
    }
  }

  private suspend fun handle(event: TapePlayerEvent) {
    when (event) {
      is TapePlayerEvent.Ended -> {
        if (transport == Transport.Playing || transport == Transport.Cue || transport == Transport.Paused) tapeEnd()
      }
      is TapePlayerEvent.ShuttleReachedEdge -> {
        when {
          !atEdge(event.edge) -> Unit
          event.edge == TapeEdge.End && transport == Transport.Cue -> tapeEnd()
          event.edge == TapeEdge.Start && transport == Transport.Review -> tapeStart()
        }
      }
      is TapePlayerEvent.Failed -> {
        // An empty deck has no tape to fail: the load that failed already answered its insert.
        if (transport == Transport.Empty) return
        emit(DeckEvent.Failed(event.error))
        if (transport.showsPicture) stopTape()
      }
      TapePlayerEvent.FirstFrameShown, is TapePlayerEvent.SeekCompleted -> {}
    }
  }

  private suspend fun tick() {
    settle.endIfDue()
    when {
      winder.winding -> {
        if (winder.advance()) endWind(reachedEdge = true)
      }
      transport == Transport.Paused && pausedAt?.let { it.elapsedNow() >= timings.pauseTimeout } == true -> {
        pausedAt = null
        become(Transport.Stopped)
        emit(DeckEvent.Stopped)
        delay(timings.stop)
      }
    }
  }

  private fun mayAutoPlay(): Boolean =
    settings().autoPlay && !standingBy && mutableState.value.pending != DeckButton.Eject

  private suspend fun startPlay() {
    if (atEnd()) {
      rewindThenPlay()
      return
    }
    player.play()
    become(Transport.Playing)
    settle.begin(ServoSettle.LockIn, timings.playLockIn)
    emit(DeckEvent.PlayEngaged)
    delay(timings.playStart)
  }

  private suspend fun resume() {
    pausedAt = null
    player.play()
    become(Transport.Playing)
    emit(DeckEvent.PlayEngaged)
    delay(timings.resume)
  }

  private fun pauseTape(leavingSearch: Boolean) {
    player.pause()
    pausedAt = timeSource.markNow()
    become(Transport.Paused)
    if (leavingSearch) {
      settle.begin(ServoSettle.Search, timings.searchSettle)
      emit(DeckEvent.SearchEnded)
    }
    emit(DeckEvent.Paused)
  }

  private suspend fun stopTape() {
    val leavingSearch = transport.searching
    releaseTape()
    become(Transport.Stopped)
    emit(DeckEvent.Stopped)
    if (leavingSearch) {
      settle.hold(ServoSettle.Search, timings.searchSettle)
      delay((timings.stop - timings.searchSettle).coerceAtLeast(Duration.ZERO))
    } else {
      delay(timings.stop)
    }
  }

  private suspend fun shuttle(direction: DeckDirection) {
    when (transport) {
      Transport.Playing -> {
        search.enter(direction)
      }
      Transport.Cue -> {
        if (direction == DeckDirection.Backward) search.enter(direction)
      }
      Transport.Review -> {
        if (direction == DeckDirection.Forward) search.enter(direction)
      }
      Transport.Paused -> {
        pausedAt = null
        search.enter(direction)
      }
      Transport.Stopped -> {
        winder.start(direction)
      }
      Transport.FastForward -> {
        if (direction == DeckDirection.Backward) winder.start(direction)
      }
      Transport.Rewind -> {
        if (direction == DeckDirection.Forward) winder.start(direction)
      }
      Transport.Empty, Transport.Loading, Transport.Ejecting -> {}
    }
  }

  private suspend fun tapeEnd() {
    player.pause()
    become(Transport.Stopped)
    mutableState.update { it.copy(counter = it.duration) }
    emit(DeckEvent.TapeEnd)
    emit(DeckEvent.Stopped)
    delay(timings.stop)
    if (settings().autoRewind) winder.start(DeckDirection.Backward, AfterWind.AutoRewind)
  }

  private fun rewindThenPlay() {
    player.pause()
    pausedAt = null
    become(Transport.Stopped)
    mutableState.update { it.copy(counter = it.duration) }
    winder.start(DeckDirection.Backward, AfterWind.Play)
  }

  private suspend fun tapeStart() {
    player.pause()
    // The player can be left unable to play after a search that ran into the start. A seek there resets it.
    player.seekTo(Duration.ZERO)
    become(Transport.Stopped)
    mutableState.update { it.copy(counter = Duration.ZERO) }
    emit(DeckEvent.TapeStart)
    emit(DeckEvent.Stopped)
    delay(timings.stop)
  }

  private suspend fun endWind(
    reachedEdge: Boolean,
    rests: Boolean = true,
  ) {
    val indexed = winder.indexing && reachedEdge
    val playing = winder.end(reachedEdge) ?: return
    if (playing) {
      startPlay()
      return
    }
    if (!rests || indexed) return
    emit(DeckEvent.Stopped)
    delay(timings.stop)
  }

  private fun releaseTape() {
    val leavingSearch = transport.searching
    player.pause()
    pausedAt = null
    if (leavingSearch) emit(DeckEvent.SearchEnded)
  }

  private fun atEdge(edge: TapeEdge): Boolean {
    val state = mutableState.value
    val target = if (edge == TapeEdge.End) state.duration else Duration.ZERO
    return (state.counter - target).absoluteValue <= EdgeTolerance
  }

  private fun atEnd(): Boolean = mutableState.value.run { duration > Duration.ZERO && counter >= duration }

  private fun become(
    transport: Transport,
    phase: DeckPhase? = null,
    indexTarget: Int? = null,
  ) {
    settle.forget()
    mutableState.update {
      it.copy(
        transport = transport,
        searchRate = null,
        phase = phase,
        settle = null,
        settleLength = Duration.ZERO,
        indexTarget = indexTarget,
      )
    }
  }

  private fun emit(event: DeckEvent) {
    mutableEvents.tryEmit(event)
  }
}

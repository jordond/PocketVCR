package com.pocketvcr.feature.deck.domain

import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.deck.DeckButton
import com.pocketvcr.core.domain.deck.DeckEvent
import com.pocketvcr.core.domain.deck.DeckPhase
import com.pocketvcr.core.domain.deck.DeckSettings
import com.pocketvcr.core.domain.deck.DeckState
import com.pocketvcr.core.domain.deck.DeckTimings
import com.pocketvcr.core.domain.deck.Direction
import com.pocketvcr.core.domain.deck.Settle
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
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

/** How far from an end of the tape the counter may be for a report that the picture search ran into it to be believed. */
private val EdgeTolerance = 2.seconds

/**
 * One coroutine owns the transport. It takes a button, a player event or a timer, one at a time,
 * and a transition is a `delay` inside that coroutine, which is what makes a transition
 * uninterruptible: whatever arrives meanwhile waits in a channel.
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
  private val commands = Channel<Command>(Channel.UNLIMITED)
  private val playerEvents = Channel<TapePlayerEvent>(Channel.UNLIMITED)
  private var pausedAt: ComparableTimeMark? = null

  /**
   * The screen is out of sight, which outlasts the command that said so: a tape that loads meanwhile
   * does not play. A stand-by that was ended before its command was reached is not carried out.
   */
  private var standingBy = false
  private val settle = DeckSettle(mutableState, timeSource)
  private val winder =
    DeckWinder(player, mutableState, timeSource, timings, { to, index -> become(to, indexTarget = index) }, ::emit)
  private val search = DeckSearch(player, mutableState, settle, timings, { become(it) }, ::emit)
  private val mechanism =
    DeckMechanism(player, scope, mutableState, timings, winder, { to, phase -> become(to, phase) }, ::emit)
  private val indexer = DeckIndexer(winder, mutableState, timings, ::releaseTape)

  /** Only the newest look matters, so a slider that is dragged does not queue one change per step. */
  private val looks = MutableStateFlow<VhsLook?>(null)

  /** Where each video's crop was last slid to. Only the newest of each matters, as with a look. */
  private val crops = MutableStateFlow<Map<PartId, Float>>(emptyMap())

  /** The tube's ratio while ZOOM is on. Only the newest matters, and it outlasts the tape. */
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
    commands.send(Command.Insert(parts, frame, look, startAt, done, holdPlay))
    return done.await()
  }

  override fun play() = press(DeckButton.Play, Command.Play)

  override fun pause() = press(DeckButton.Pause, Command.Pause)

  override fun stop() = press(DeckButton.Stop, Command.Stop)

  override fun standBy() {
    standingBy = true
    commands.trySend(Command.StandBy)
  }

  override fun endStandBy() {
    standingBy = false
  }

  override fun fastForward() = press(DeckButton.FastForward, Command.Shuttle(Direction.Forward))

  override fun rewind() = press(DeckButton.Rewind, Command.Shuttle(Direction.Backward))

  override fun indexForward() = press(DeckButton.IndexForward, Command.Index(IndexRequest.Forward))

  override fun indexBack() = press(DeckButton.IndexBack, Command.Index(IndexRequest.Back))

  override fun index(to: Int) {
    standingBy = false
    commands.trySend(Command.Index(IndexRequest.To(to)))
  }

  override fun holdSearch(held: Boolean) {
    commands.trySend(Command.HoldSearch(held))
  }

  override fun releaseSearch() {
    commands.trySend(Command.ReleaseSearch)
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
    commands.send(Command.Eject(done))
    done.await()
  }

  private fun press(
    button: DeckButton,
    command: Command,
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
          commands.onReceive { Input.Do(lastOf(it)) }
          playerEvents.onReceive { Input.Player(it) }
          if (timeout != null) onTimeout(timeout) { Input.Tick }
        }
      when (input) {
        is Input.Do -> input.commands.forEach { handle(it) }
        is Input.Player -> handle(input.event)
        Input.Tick -> tick()
      }
    }
  }

  /**
   * A stand-by that has ended since it was asked for is taken out before the last button is chosen,
   * so that it does not win over a button pressed before it and then do nothing.
   */
  private fun lastOf(first: Command): List<Command> =
    buildList {
      add(first)
      while (true) add(commands.tryReceive().getOrNull() ?: break)
    }.filterNot { it == Command.StandBy && !standingBy }.lastWins()

  private fun idleTimeout(): Duration? =
    listOfNotNull(
      if (transport.winding) timings.windTick else null,
      if (transport == Transport.Paused) pausedAt?.let(::untilPauseTimeout) else null,
      settle.untilDue(),
    ).minOrNull()

  private fun untilPauseTimeout(since: ComparableTimeMark): Duration =
    (timings.pauseTimeout - since.elapsedNow()).coerceAtLeast(Duration.ZERO)

  private suspend fun handle(command: Command) {
    if (command.isButton) mutableState.update { it.copy(pending = null) }
    when (command) {
      is Command.Insert -> {
        if (mechanism.insert(command) && !command.holdPlay && mayAutoPlay()) startPlay()
      }
      Command.Play -> {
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
      Command.Pause -> {
        when (transport) {
          Transport.Playing -> pauseTape(leavingSearch = false)
          Transport.Cue, Transport.Review -> pauseTape(leavingSearch = true)
          Transport.Paused -> resume()
          else -> Unit
        }
      }
      Command.Stop -> {
        when {
          transport.showsPicture -> stopTape()
          transport.winding -> endWind(reachedEdge = false)
          else -> Unit
        }
      }
      Command.StandBy -> {
        when {
          !standingBy -> Unit
          transport == Transport.Playing -> pauseTape(leavingSearch = false)
          transport.searching -> pauseTape(leavingSearch = true)
          transport.winding -> winder.rest()
          else -> Unit
        }
      }
      is Command.Shuttle -> {
        shuttle(command.direction)
      }
      is Command.Index -> {
        indexer.request(command.request, transport)
      }
      is Command.HoldSearch -> {
        if (transport.searching) search.hold(command.held)
      }
      Command.ReleaseSearch -> {
        if (transport.searching) search.leave()
      }
      is Command.Eject -> {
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
    settle.begin(Settle.LockIn, timings.playLockIn)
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
      settle.begin(Settle.Search, timings.searchSettle)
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
      settle.hold(Settle.Search, timings.searchSettle)
      delay((timings.stop - timings.searchSettle).coerceAtLeast(Duration.ZERO))
    } else {
      delay(timings.stop)
    }
  }

  private suspend fun shuttle(direction: Direction) {
    when (transport) {
      Transport.Playing -> {
        search.enter(direction)
      }
      Transport.Cue -> {
        if (direction == Direction.Backward) search.enter(direction)
      }
      Transport.Review -> {
        if (direction == Direction.Forward) search.enter(direction)
      }
      Transport.Paused -> {
        pausedAt = null
        search.enter(direction)
      }
      Transport.Stopped -> {
        winder.start(direction)
      }
      Transport.FastForward -> {
        if (direction == Direction.Backward) winder.start(direction)
      }
      Transport.Rewind -> {
        if (direction == Direction.Forward) winder.start(direction)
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
    if (settings().autoRewind) winder.start(Direction.Backward, AfterWind.AutoRewind)
  }

  private fun rewindThenPlay() {
    player.pause()
    pausedAt = null
    become(Transport.Stopped)
    mutableState.update { it.copy(counter = it.duration) }
    winder.start(Direction.Backward, AfterWind.Play)
  }

  private suspend fun tapeStart() {
    player.pause()
    // The player can be left unable to play after a search that ran into the start; a seek there resets it.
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

package com.pocketvcr.feature.deck.domain

import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.deck.DeckButton
import com.pocketvcr.core.domain.deck.DeckEvent
import com.pocketvcr.core.domain.deck.DeckPhase
import com.pocketvcr.core.domain.deck.DeckSettings
import com.pocketvcr.core.domain.deck.DeckState
import com.pocketvcr.core.domain.deck.DeckTimings
import com.pocketvcr.core.domain.deck.Direction
import com.pocketvcr.core.domain.deck.MechanismStep
import com.pocketvcr.core.domain.deck.Settle
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.TapeEdge
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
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
  private val settle = DeckSettle(mutableState, timeSource)
  private val winder = DeckWinder(player, mutableState, timeSource, timings, ::become, ::emit)

  /** Only the newest look matters, so a slider that is dragged does not queue one change per step. */
  private val looks = MutableStateFlow<VhsLook?>(null)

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
    scope.launch { run() }
  }

  override suspend fun insert(
    video: VideoRef,
    look: VhsLook,
  ): MediaError? {
    val done = CompletableDeferred<MediaError?>()
    commands.send(Command.Insert(video, look, done))
    return done.await()
  }

  override fun play() = press(DeckButton.Play, Command.Play)

  override fun pause() = press(DeckButton.Pause, Command.Pause)

  override fun stop() = press(DeckButton.Stop, Command.Stop)

  override fun fastForward() = press(DeckButton.FastForward, Command.Shuttle(Direction.Forward))

  override fun rewind() = press(DeckButton.Rewind, Command.Shuttle(Direction.Backward))

  override fun holdSearch(held: Boolean) {
    commands.trySend(Command.HoldSearch(held))
  }

  override fun releaseSearch() {
    commands.trySend(Command.ReleaseSearch)
  }

  override fun setLook(look: VhsLook) {
    looks.value = look
  }

  override suspend fun eject() {
    val done = CompletableDeferred<Unit>()
    mutableState.update { it.copy(pending = DeckButton.Eject) }
    commands.send(Command.Eject(done))
    done.await()
  }

  private fun press(
    button: DeckButton,
    command: Command,
  ) {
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

  private fun lastOf(first: Command): List<Command> =
    buildList {
      add(first)
      while (true) add(commands.tryReceive().getOrNull() ?: break)
    }.lastWins()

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
        insert(command)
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
            leaveSearch()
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
          else -> {
            Unit
          }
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
      is Command.Shuttle -> {
        shuttle(command.direction)
      }
      is Command.HoldSearch -> {
        if (transport.searching) holdSearchAt(command.held)
      }
      Command.ReleaseSearch -> {
        if (transport.searching) leaveSearch()
      }
      is Command.Eject -> {
        eject(command)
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
      TapePlayerEvent.FirstFrameShown, is TapePlayerEvent.SeekCompleted -> {
        Unit
      }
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

  private suspend fun insert(command: Command.Insert) {
    if (transport != Transport.Empty) {
      command.done.complete(MediaError.Busy)
      return
    }
    become(Transport.Loading, DeckPhase(MechanismStep.Seating, timings.loadSeat))
    emit(DeckEvent.Inserted)
    val loading = scope.async { player.load(command.video, command.look) }
    delay(timings.loadLand)
    emit(DeckEvent.Landed)
    delay(timings.loadSeat - timings.loadLand)
    if (!loading.isCompleted || loading.await() == null) {
      enter(DeckPhase(MechanismStep.Threading, timings.loadThread))
      emit(DeckEvent.Seated)
      delay(timings.loadThread)
    }
    loading.await()?.let { error ->
      mutableState.value = DeckState()
      emit(DeckEvent.Failed(error))
      command.done.complete(error)
      return
    }
    mutableState.value =
      DeckState(
        transport = Transport.Stopped,
        duration = player.state.value.duration ?: Duration.ZERO,
        pending = mutableState.value.pending,
      )
    emit(DeckEvent.Threaded)
    command.done.complete(null)
    if (settings().autoPlay && mutableState.value.pending != DeckButton.Eject) startPlay()
  }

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
        enterSearch(direction)
      }
      Transport.Cue -> {
        if (direction == Direction.Backward) enterSearch(direction)
      }
      Transport.Review -> {
        if (direction == Direction.Forward) enterSearch(direction)
      }
      Transport.Paused -> {
        player.stepFrames(direction.sign.toInt())
        pausedAt = timeSource.markNow()
        emit(DeckEvent.FrameStepped)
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
      Transport.Empty, Transport.Loading, Transport.Ejecting -> {
        Unit
      }
    }
  }

  private suspend fun enterSearch(direction: Direction) {
    val rate = direction.sign * timings.searchRate
    player.beginShuttle(rate)
    mutableState.update {
      it.copy(
        transport = if (direction == Direction.Forward) Transport.Cue else Transport.Review,
        searchRate = rate,
      )
    }
    emit(DeckEvent.SearchStarted(direction))
    settle.hold(Settle.Search, timings.searchSettle)
  }

  private fun holdSearchAt(held: Boolean) {
    val direction = if (transport == Transport.Cue) Direction.Forward else Direction.Backward
    val rate = direction.sign * if (held) timings.heldSearchRate else timings.searchRate
    player.beginShuttle(rate)
    mutableState.update { it.copy(searchRate = rate) }
  }

  private suspend fun leaveSearch() {
    player.play()
    become(Transport.Playing)
    emit(DeckEvent.SearchEnded)
    settle.hold(Settle.Search, timings.searchSettle)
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
    val playing = winder.end(reachedEdge) ?: return
    if (playing) {
      startPlay()
      return
    }
    if (!rests) return
    emit(DeckEvent.Stopped)
    delay(timings.stop)
  }

  private fun releaseTape() {
    val leavingSearch = transport.searching
    player.pause()
    pausedAt = null
    if (leavingSearch) emit(DeckEvent.SearchEnded)
  }

  private suspend fun eject(command: Command.Eject) {
    when {
      transport.showsPicture -> releaseTape()
      transport.winding -> endWind(reachedEdge = false, rests = false)
    }
    if (transport != Transport.Empty) {
      winder.rewindForEject()
      become(Transport.Ejecting, DeckPhase(MechanismStep.Unthreading, timings.ejectUnthread))
      emit(DeckEvent.EjectStarted)
      delay(timings.ejectUnthread)
      enter(DeckPhase(MechanismStep.Unseating, timings.ejectUnseat))
      delay(timings.ejectUnseat)
      player.unload()
      mutableState.value = DeckState()
      emit(DeckEvent.Ejected)
    }
    command.done.complete(Unit)
    command.alsoDone.forEach { it.complete(Unit) }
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
  ) {
    settle.forget()
    mutableState.update {
      it.copy(transport = transport, searchRate = null, phase = phase, settle = null, settleLength = Duration.ZERO)
    }
  }

  private fun enter(phase: DeckPhase) = mutableState.update { it.copy(phase = phase) }

  private fun emit(event: DeckEvent) {
    mutableEvents.tryEmit(event)
  }
}

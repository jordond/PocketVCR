package app.bekindrewind.feature.deck.domain

import app.bekindrewind.core.domain.deck.Deck
import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.domain.deck.DeckPhase
import app.bekindrewind.core.domain.deck.DeckSettings
import app.bekindrewind.core.domain.deck.DeckState
import app.bekindrewind.core.domain.deck.DeckTimings
import app.bekindrewind.core.domain.deck.Direction
import app.bekindrewind.core.domain.deck.MechanismStep
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.TapeEdge
import app.bekindrewind.core.platform.media.TapePlayer
import app.bekindrewind.core.platform.media.TapePlayerEvent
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
import kotlin.math.abs
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.TimeSource

private const val EventBuffer = 32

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
  private var wind: Wind? = null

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
    when {
      transport.winding -> timings.windTick
      transport == Transport.Paused -> pausedAt?.let(::untilPauseTimeout)
      else -> null
    }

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
            resume()
          }
          Transport.Cue, Transport.Review -> {
            leaveSearch()
          }
          Transport.FastForward, Transport.Rewind -> {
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
        if (transport == Transport.Playing || transport == Transport.Cue) tapeEnd()
      }
      is TapePlayerEvent.ShuttleReachedEdge -> {
        when {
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
    val winding = wind
    when {
      winding != null -> {
        if (winding.finished) {
          endWind(reachedEdge = true)
        } else {
          mutableState.update { it.copy(counter = winding.position()) }
        }
      }
      transport == Transport.Paused -> {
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
    delay(timings.loadSeat)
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
    if (atEnd()) return
    player.play()
    become(Transport.Playing)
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
    if (leavingSearch) emit(DeckEvent.SearchEnded)
    emit(DeckEvent.Paused)
  }

  private suspend fun stopTape() {
    releaseTape()
    become(Transport.Stopped)
    emit(DeckEvent.Stopped)
    delay(timings.stop)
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
        startWind(direction)
      }
      Transport.FastForward -> {
        if (direction == Direction.Backward) startWind(direction)
      }
      Transport.Rewind -> {
        if (direction == Direction.Forward) startWind(direction)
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
    settle()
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
    settle()
  }

  private suspend fun settle() {
    mutableState.update { it.copy(settling = true) }
    try {
      delay(timings.searchSettle)
    } finally {
      mutableState.update { it.copy(settling = false) }
    }
  }

  private suspend fun tapeEnd() {
    player.pause()
    mutableState.update { it.copy(transport = Transport.Stopped, counter = it.duration, searchRate = null) }
    emit(DeckEvent.TapeEnd)
    emit(DeckEvent.Stopped)
    delay(timings.stop)
    if (settings().autoRewind) startWind(Direction.Backward)
  }

  private suspend fun tapeStart() {
    player.pause()
    mutableState.update { it.copy(transport = Transport.Stopped, counter = Duration.ZERO, searchRate = null) }
    emit(DeckEvent.TapeStart)
    emit(DeckEvent.Stopped)
    delay(timings.stop)
  }

  private fun startWind(direction: Direction) {
    val current = mutableState.value
    val target = if (direction == Direction.Forward) current.duration else Duration.ZERO
    if (current.counter == target) {
      emit(if (direction == Direction.Forward) DeckEvent.TapeEnd else DeckEvent.TapeStart)
      return
    }
    val share = abs((target - current.counter) / current.duration)
    wind =
      Wind(
        from = current.counter,
        to = target,
        travel = (timings.fullWind * share).coerceAtLeast(timings.windTick),
        started = timeSource.markNow(),
      )
    become(if (direction == Direction.Forward) Transport.FastForward else Transport.Rewind)
    emit(DeckEvent.WindStarted(direction))
  }

  /** No video is decoded while winding, so the player is moved once, to where the tape stopped. */
  private suspend fun endWind(
    reachedEdge: Boolean,
    rests: Boolean = true,
  ) {
    val winding = wind ?: return
    val position = if (reachedEdge) winding.to else winding.position()
    wind = null
    player.seekTo(position)
    mutableState.update { it.copy(transport = Transport.Stopped, counter = position) }
    emit(DeckEvent.WindEnded)
    if (reachedEdge) emit(if (position == Duration.ZERO) DeckEvent.TapeStart else DeckEvent.TapeEnd)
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

  private fun atEnd(): Boolean = mutableState.value.run { duration > Duration.ZERO && counter >= duration }

  private fun become(
    transport: Transport,
    phase: DeckPhase? = null,
  ) {
    mutableState.update { it.copy(transport = transport, searchRate = null, phase = phase) }
  }

  private fun enter(phase: DeckPhase) = mutableState.update { it.copy(phase = phase) }

  private fun emit(event: DeckEvent) {
    mutableEvents.tryEmit(event)
  }
}

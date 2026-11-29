package com.pocketvcr.core.data.analytics

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.AnalyticsStatus
import com.pocketvcr.core.model.analytics.usageCountsWanted
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.platform.analytics.DeviceFacts
import com.pocketvcr.core.platform.analytics.EventSender
import com.pocketvcr.core.platform.analytics.SendOutcome
import com.pocketvcr.core.platform.app.AppForeground
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.app.AppLocale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private val Log = Logger.withTag("Analytics")

private data class Recorded(
  val event: AnalyticsEvent,
  val at: Long,
)

private sealed interface Signal {
  data class Front(
    val inFront: Boolean,
  ) : Signal

  data class Switches(
    val on: Boolean,
    val wanted: Boolean,
    val noticeShown: Boolean,
  ) : Signal

  data object Arrived : Signal

  data object SendNow : Signal
}

/**
 * Loses usage counts on purpose: losing events is always preferred to a dropped frame, a slower
 * launch, a slower copy or a stuck request.
 *
 * [track] builds nothing but a pair and offers it to a channel that drops its oldest when full. One
 * consumer on [dispatcher], a view of the background dispatcher that runs one thing at a time, does
 * everything else, so nothing here is concurrent with itself and nothing needs a lock. The sender is a
 * child of the consumer on the same dispatcher, so the consumer can cancel it when the switch goes off.
 *
 * Nothing is read at launch: the consumer waits for the stored settings, which the app reads anyway,
 * and opens the analytics ID and the queue only when it first writes or sends.
 */
internal class AnalyticsPipeline(
  private val scope: CoroutineScope,
  private val dispatcher: CoroutineDispatcher,
  private val clock: Clock,
  private val settings: SettingsRepository,
  private val membership: MembershipRepository,
  private val foreground: AppForeground,
  private val appInfo: AppInfo,
  private val locale: AppLocale,
  private val ids: AnalyticsIds,
  private val segments: QueueSegments,
  private val sender: EventSender,
  private val facts: DeviceFacts,
  private val random: Random = Random.Default,
) : AnalyticsRun {
  private val recorded = Channel<Recorded>(PipelineLimits.Channel, BufferOverflow.DROP_OLDEST)
  private val signals = Channel<Signal>(Channel.UNLIMITED)
  private val automation = MutableStateFlow(false)
  private val state = MutableStateFlow(AnalyticsStatus())

  // Everything below is touched only on [dispatcher].
  private var switchedOn = true
  private var applied: Signal.Switches? = null
  private var wanted = true
  private var noticed = false
  private var inFront = false
  private var retired = false
  private val beforeNotice = ArrayDeque<QueuedEvent>()
  private val waiting = mutableListOf<QueuedEvent>()
  private var onDisk: MutableList<QueueSegmentRef>? = null
  private var session: String? = null
  private var lastEventAt = 0L
  private var sending: Job? = null
  private var arriving: Job? = null
  private var notBefore = 0L
  private var failures = 0
  private var lastSendAt: Long? = null
  private var eraseRetried = false

  override val available: Boolean get() = true

  override val on: StateFlow<Boolean> = setting { it.usageCounts }

  override val inDebugBuilds: StateFlow<Boolean> = setting { it.usageCountsInDebugBuilds }

  override val noticeShown: StateFlow<Boolean> = setting { it.usageCountsNoticeShown }

  override val status: StateFlow<AnalyticsStatus> = state.asStateFlow()

  @OptIn(ExperimentalAtomicApi::class)
  private val started = AtomicBoolean(false)

  @OptIn(ExperimentalAtomicApi::class)
  override fun start() {
    if (!started.compareAndSet(expectedValue = false, newValue = true)) return
    scope.launch(dispatcher) { consume() }
    scope.launch(dispatcher) { foreground.inFront.collect { signals.send(Signal.Front(it)) } }
  }

  override fun track(event: AnalyticsEvent) {
    recorded.trySend(Recorded(event, clock.now().toEpochMilliseconds()))
  }

  override suspend fun setOn(on: Boolean) = settings.update { it.copy(usageCounts = on) }

  override suspend fun setInDebugBuilds(on: Boolean) = settings.update { it.copy(usageCountsInDebugBuilds = on) }

  override suspend fun markNoticeShown() = settings.update { it.copy(usageCountsNoticeShown = true) }

  override fun sendNow() {
    signals.trySend(Signal.SendNow)
  }

  override fun setAutomation(on: Boolean) {
    automation.value = on
  }

  private fun setting(read: (AppSettings) -> Boolean): StateFlow<Boolean> =
    settings.settings.map(read).stateIn(scope, SharingStarted.Eagerly, read(settings.settings.value))

  private suspend fun consume() {
    guarded { open() }
    while (true) {
      guarded {
        // A signal goes before an event: `select` takes its first clause when both are ready.
        select {
          signals.onReceive { handle(it) }
          recorded.onReceive { record(it) }
        }
      }
    }
  }

  // Nothing here may reach the app: a failure costs the events in hand and is logged at debug level.
  private suspend fun guarded(block: suspend () -> Unit) {
    try {
      block()
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (
      // Throwable, not Exception: a linkage error here must cost counts, never the app.
      failure: Throwable,
    ) {
      Log.d(failure) { "The usage counts failed" }
    }
  }

  private suspend fun open() {
    val stored = settings.stored()
    membership.storedStanding()
    apply(switchesOf(stored, automation.value), opening = true)
    scope.launch(dispatcher) {
      // The settings in hand are the defaults until the stored ones arrive there too.
      combine(settings.settings.dropWhile { it != stored }, automation, ::switchesOf)
        .distinctUntilChanged()
        .collect { signals.send(it) }
    }
  }

  private fun switchesOf(
    settings: AppSettings,
    automation: Boolean,
  ) = Signal.Switches(
    on = settings.usageCounts,
    wanted =
      usageCountsWanted(
        on = settings.usageCounts,
        debugBuild = appInfo.isDebugBuild,
        inDebugBuilds = settings.usageCountsInDebugBuilds,
        automation = automation,
      ),
    noticeShown = settings.usageCountsNoticeShown,
  )

  private suspend fun handle(signal: Signal) {
    when (signal) {
      is Signal.Switches -> {
        apply(signal, opening = false)
      }
      // The app is behind until its root is first shown, and that is no leaving.
      is Signal.Front -> {
        if (signal.inFront) {
          arrived()
        } else if (inFront) {
          left()
        }
      }
      Signal.Arrived -> {
        afterArriving()
      }
      Signal.SendNow -> {
        write()
        notBefore = 0
        send()
      }
    }
  }

  private suspend fun apply(
    switches: Signal.Switches,
    opening: Boolean,
  ) {
    // The settings in hand say again what the stored ones said at the opening.
    if (switches == applied) return
    applied = switches
    val turnedOff = !opening && switchedOn && !switches.on
    switchedOn = switches.on
    wanted = switches.wanted
    noticed = switches.noticeShown
    when {
      turnedOff -> reset()
      // At launch nothing is on disk to drop: the queue was emptied when the switch went off.
      !wanted -> discard(disk = !opening)
      noticed -> release()
    }
    publish()
  }

  // Forgetting the ID remembers the erasure first, so a failed one is asked again at the next launch.
  private suspend fun reset() {
    sending?.cancelAndJoin()
    sending = null
    discard(disk = true)
    val id = ids.forget()
    if (id != null) erase(id)
    notBefore = 0
    failures = 0
  }

  private fun discard(disk: Boolean) {
    var more = true
    while (more) more = recorded.tryReceive().isSuccess
    beforeNotice.clear()
    waiting.clear()
    if (disk) {
      if (onDisk?.isEmpty() != true) segments.clear()
      onDisk = mutableListOf()
    }
    session = null
  }

  private fun erase(id: String) {
    scope.launch(dispatcher) {
      guarded { if (sender.erase(id)) ids.erased(id) else Log.d { "The usage counts were not erased" } }
    }
  }

  private suspend fun release() {
    if (beforeNotice.isEmpty()) return
    waiting += beforeNotice
    beforeNotice.clear()
    if (!inFront || waiting.size >= PipelineLimits.WriteAt) write()
  }

  private suspend fun record(recorded: Recorded) {
    if (!wanted || retired) {
      dropped(1)
      return
    }
    val event = queued(recorded)
    if (!noticed) {
      // Before the notice, events touch neither the disk nor the network.
      if (beforeNotice.size >= PipelineLimits.BeforeNotice) {
        beforeNotice.removeFirst()
        dropped(1)
      }
      beforeNotice += event
      publish()
      return
    }
    // A write that keeps failing leaves events here, so memory has the disk's cap too.
    if (waiting.size >= PipelineLimits.QueuedEvents) {
      // removeAt(0), not removeFirst(): on a list that is JDK 21's method, which Android before 15 lacks.
      waiting.removeAt(0)
      dropped(1)
    }
    waiting += event
    when {
      // Behind, each event is written as it is recorded: a copy finishes there, and they are rare.
      !inFront -> {
        write()
      }
      waiting.size >= PipelineLimits.WriteAt -> {
        write()
        val last = lastSendAt
        if (last == null || now() - last > PipelineLimits.BetweenSends.inWholeMilliseconds) send()
      }
    }
    publish()
  }

  private fun queued(recorded: Recorded): QueuedEvent {
    val gap = recorded.at - lastEventAt
    val current = session.takeUnless { gap > PipelineLimits.SessionGap.inWholeMilliseconds } ?: newId()
    session = current
    lastEventAt = recorded.at
    return QueuedEvent(
      id = newId(),
      name = recorded.event.name,
      session = current,
      ts = recorded.at,
      standing = membership.standing.value.wire,
      props = recorded.event.props,
    )
  }

  private fun arrived() {
    inFront = true
    arriving?.cancel()
    arriving =
      scope.launch(dispatcher) {
        delay(PipelineLimits.AfterArriving)
        signals.send(Signal.Arrived)
      }
  }

  // One attempt: the system may stop the app mid-request, and the segment is then still on disk.
  private suspend fun left() {
    inFront = false
    arriving?.cancel()
    if (!wanted || retired || !noticed) return
    write()
    send()
    publish()
  }

  private suspend fun afterArriving() {
    // First, and whatever the switch says: an erasure is left over only once the switch went off.
    retryErasure()
    if (!wanted || retired || !noticed) return
    send()
  }

  private suspend fun retryErasure() {
    if (eraseRetried) return
    eraseRetried = true
    // Every ID stays pending until the server says it erased it.
    ids.pendingErasures().forEach(::erase)
  }

  private suspend fun write() {
    if (waiting.isEmpty() || !noticed) return
    val head = head()
    val queue = disk()
    waiting.chunked(PipelineLimits.Batch).forEach { events ->
      val written = segments.write(head, events, now())
      if (written == null) dropped(events.size) else queue += written
    }
    waiting.clear()
    trim(queue)
  }

  private fun trim(queue: MutableList<QueueSegmentRef>) {
    // While a segment is being sent the queue is left alone: the next write or send trims it.
    if (sending?.isActive == true) return
    val oldest = now() - PipelineLimits.QueuedFor.inWholeMilliseconds
    while (queue.isNotEmpty()) {
      val first = queue.first()
      val over =
        first.writtenAt < oldest ||
          queue.sumOf { it.events } > PipelineLimits.QueuedEvents ||
          queue.sumOf { it.bytes } > PipelineLimits.QueuedBytes
      if (!over) break
      segments.delete(first)
      queue.removeAt(0)
      dropped(first.events)
    }
  }

  private fun disk(): MutableList<QueueSegmentRef> = onDisk ?: segments.list().toMutableList().also { onDisk = it }

  private suspend fun head(): BatchHead =
    BatchHead(
      install = ids.id(),
      platform = appInfo.platform.wire,
      version = HeadFields.version(appInfo.version?.value),
      build = HeadFields.build(appInfo.build?.value),
      os = HeadFields.os(facts.os),
      model = HeadFields.model(facts.model),
      language = HeadFields.language(locale.languageTag),
      form = facts.form.wire,
      debug = appInfo.isDebugBuild,
    )

  // A failure only sets the time before which nothing is sent. It starts no loop and no timer, and the
  // next trigger looks at the time again.
  private fun send() {
    if (retired || sending?.isActive == true || now() < notBefore) return
    val queue = disk()
    trim(queue)
    if (queue.isEmpty()) return
    lastSendAt = now()
    sending =
      scope.launch(dispatcher) {
        guarded {
          var goOn = true
          while (goOn) goOn = queue.isNotEmpty() && sendOldestThenGoOn(queue)
          publish()
        }
      }
  }

  private suspend fun sendOldestThenGoOn(queue: MutableList<QueueSegmentRef>): Boolean {
    val ref = queue.first()
    val segment = segments.read(ref)
    if (segment == null || segment.events.isEmpty()) {
      drop(queue, ref)
      return true
    }
    return when (val answer = sender.send(batchBody(segment.head, segment.events, sentAt = now()))) {
      SendOutcome.Stored -> {
        segments.delete(ref)
        queue.remove(ref)
        failures = 0
        state.update { it.copy(sent = it.sent + segment.events.size, lastError = null) }
        true
      }
      SendOutcome.Refused -> {
        // It will never be accepted, and sent again it would hold back everything behind it.
        drop(queue, ref)
        true
      }
      SendOutcome.Retired -> {
        retired = true
        discard(disk = true)
        state.update { it.copy(lastError = "retired") }
        false
      }
      is SendOutcome.Wait -> {
        notBefore = now() + answer.seconds.seconds.inWholeMilliseconds
        state.update { it.copy(lastError = "rate limited") }
        false
      }
      is SendOutcome.Failed -> {
        failures += 1
        notBefore = now() + backoff(failures).inWholeMilliseconds
        // Debug only: an info line becomes a Sentry breadcrumb, and a phone with no signal must leave none.
        Log.d { "The usage counts were not sent: ${answer.reason}" }
        state.update { it.copy(lastError = answer.reason) }
        false
      }
    }
  }

  private fun drop(
    queue: MutableList<QueueSegmentRef>,
    ref: QueueSegmentRef,
  ) {
    segments.delete(ref)
    queue.remove(ref)
    dropped(ref.events)
  }

  private fun backoff(failures: Int): Duration {
    val base = PipelineLimits.Backoff[(failures - 1).coerceIn(0, PipelineLimits.Backoff.lastIndex)]
    return base * (1 + PipelineLimits.Jitter * (random.nextDouble() * 2 - 1))
  }

  private fun dropped(count: Int) {
    state.update { it.copy(dropped = it.dropped + count) }
  }

  private fun publish() {
    val queued = beforeNotice.size + waiting.size + (onDisk?.sumOf { it.events } ?: 0)
    state.update { it.copy(id = ids.known, queued = queued) }
  }

  private fun now(): Long = clock.now().toEpochMilliseconds()

  private fun newId(): String = ids.newId()
}

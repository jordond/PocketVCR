package com.pocketvcr.core.data.analytics

import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.ScreenKind
import com.pocketvcr.core.model.app.AppBuild
import com.pocketvcr.core.model.app.AppPlatform
import com.pocketvcr.core.model.app.AppVersion
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.platform.analytics.DeviceFacts
import com.pocketvcr.core.platform.analytics.FakeSender
import com.pocketvcr.core.platform.analytics.FormFactor
import com.pocketvcr.core.platform.analytics.SendOutcome
import com.pocketvcr.core.platform.app.AppLocale
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.core.platform.app.FakeAppInfo
import com.pocketvcr.core.platform.storage.MemoryPersistedFactory
import com.pocketvcr.core.platform.storage.RecordedBackup
import com.pocketvcr.testing.schedulerClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

// 2026-11-27, so a device time is a plausible one.
private const val Start = 1_795_000_000_000L

private val Tick = 1.milliseconds

private val Shelf = AnalyticsEvent.ScreenView(ScreenKind.Shelf)

private object English : AppLocale {
  override val languageTag: String = "en-CA"
}

// Always the middle of the jitter: a backoff is exactly its base.
private object NoJitter : Random() {
  override fun nextBits(bitCount: Int): Int = 0

  override fun nextDouble(): Double = 0.5
}

private class Rig(
  scope: TestScope,
  stored: AppSettings = AppSettings(usageCountsNoticeShown = true),
  debugBuild: Boolean = false,
  vararg answers: SendOutcome,
  started: Boolean = true,
  persisted: MemoryPersistedFactory = MemoryPersistedFactory(),
) {
  val settings = FakeSettingsRepository(stored)
  val membership = FakeMembershipRepository()
  val foreground = FakeAppForeground()
  val segments = FakeQueueSegments()
  val sender = FakeSender(*answers)
  val backup = RecordedBackup()
  val ids = AnalyticsIds(persisted, backup)
  val pipeline =
    AnalyticsPipeline(
      scope = scope.backgroundScope,
      dispatcher = StandardTestDispatcher(scope.testScheduler),
      clock = scope.schedulerClock(Instant.fromEpochMilliseconds(Start)),
      settings = settings,
      membership = membership,
      foreground = foreground,
      appInfo = FakeAppInfo(AppVersion("1.2.0"), AppPlatform.Android, debugBuild, build = AppBuild.parse("42")),
      locale = English,
      ids = ids,
      segments = segments,
      sender = sender,
      facts = DeviceFacts(os = "16.1", model = "SM-F966B", form = FormFactor.Foldable),
      random = NoJitter,
    ).also { if (started) it.start() }

  val status get() = pipeline.status.value

  fun track(count: Int = 1) = repeat(count) { pipeline.track(Shelf) }

  val sent: List<String>
    get() =
      sender.bodies.flatMap { body ->
        Json.parseToJsonElement(body).jsonObject.getValue("events").jsonArray.map {
          it.jsonObject
            .getValue("name")
            .jsonPrimitive.content
        }
      }
}

class AnalyticsPipelineTest {
  private fun TestScope.rig(
    stored: AppSettings = AppSettings(usageCountsNoticeShown = true),
    debugBuild: Boolean = false,
    vararg answers: SendOutcome,
  ) = Rig(this, stored, debugBuild, *answers).also { runCurrent() }

  @Test
  fun track_beforeStart_isSentAfterIt() =
    runTest {
      val rig = Rig(this, started = false)
      rig.track(2)
      rig.foreground.arrive()
      runCurrent()
      rig.foreground.leave()
      runCurrent()

      assertEquals(emptyList(), rig.sent)

      rig.pipeline.start()
      runCurrent()
      rig.foreground.arrive()
      runCurrent()
      rig.foreground.leave()
      runCurrent()

      assertEquals(listOf(Shelf.name, Shelf.name), rig.sent)
    }

  @Test
  fun start_calledTwice_followsTheForegroundOnceAndSendsEachEventOnce() =
    runTest {
      val rig = Rig(this, started = false)
      rig.pipeline.start()
      rig.pipeline.start()
      runCurrent()

      assertEquals(1, (rig.foreground.inFront as MutableStateFlow).subscriptionCount.value)

      rig.track(2)
      runCurrent()

      rig.foreground.arrive()
      runCurrent()
      rig.foreground.leave()
      runCurrent()

      assertEquals(listOf(Shelf.name, Shelf.name), rig.sent)
    }

  // Also waits out the send that follows an arrival.
  private fun TestScope.inFront(rig: Rig) {
    rig.foreground.arrive()
    advanceTimeBy(PipelineLimits.AfterArriving + Tick)
  }

  @Test
  fun track_whileTheConsumerIsStalled_returnsAndKeepsOnlyTheNewest() =
    runTest {
      val rig = Rig(this)

      // Nothing has run: the consumer has not even started.
      repeat(PipelineLimits.Channel + 10) {
        rig.pipeline.track(AnalyticsEvent.TrimSaved(startMoved = it < 10, endMoved = false))
      }
      runCurrent()
      rig.foreground.arrive()
      runCurrent()
      rig.foreground.leave()
      runCurrent()

      assertEquals(PipelineLimits.Channel, rig.segments.events.size + rig.sent.size)
      // The ten oldest are the ones that went.
      val kept = (rig.segments.events.map { it.props } + rig.sender.bodies).joinToString()
      assertFalse(kept.contains("\"start\":true"))
    }

  @Test
  fun track_inFront_writesNothingUntilTwentyWait() =
    runTest {
      val rig = rig()
      inFront(rig)

      rig.track(PipelineLimits.WriteAt - 1)
      runCurrent()

      assertEquals(0, rig.segments.writes)
      assertEquals(PipelineLimits.WriteAt - 1, rig.status.queued)

      rig.track()
      runCurrent()

      assertEquals(1, rig.segments.writes)
    }

  @Test
  fun track_behind_isOnDiskAtOnce() =
    runTest {
      val rig = rig()

      rig.pipeline.track(AnalyticsEvent.CopySaved)
      runCurrent()

      assertEquals(listOf("copy_saved"), rig.segments.events.map { it.name })
      assertTrue(rig.sender.bodies.isEmpty())
    }

  @Test
  fun track_carriesTheDeviceTimeTheStandingAndASession() =
    runTest {
      val rig = rig()
      rig.membership.standing.value = Standing(ownership = Ownership(ownsTheStore = true))

      advanceTimeBy(5.seconds)
      rig.track()
      runCurrent()

      val event = rig.segments.events.single()
      assertEquals(Start + 5_000, event.ts)
      assertEquals("owner", event.standing)
      assertEquals("screen_view", event.name)
      assertEquals(36, event.session.length)
      assertNotEquals(event.id, event.session)
    }

  @Test
  fun track_afterAGapOfOverHalfAnHour_startsANewSession() =
    runTest {
      val rig = rig()

      rig.track()
      advanceTimeBy(PipelineLimits.SessionGap)
      rig.track()
      advanceTimeBy(PipelineLimits.SessionGap + Tick)
      rig.track()
      runCurrent()

      val (first, second, third) = rig.segments.events.map { it.session }
      assertEquals(first, second)
      assertNotEquals(second, third)
    }

  @Test
  fun write_namesTheDeviceInTheShapesTheServerTakes() =
    runTest {
      val rig = rig()

      rig.track()
      runCurrent()

      val head =
        rig.segments.stored.values
          .single()
          .head
      assertEquals(
        BatchHead(
          install = checkNotNull(rig.status.id),
          platform = "android",
          version = "1.2.0",
          build = "42",
          os = "16",
          model = "SM-F966B",
          language = "en",
          form = "foldable",
          debug = false,
        ),
        head,
      )
      assertEquals(listOf(AnalyticsFile), rig.backup.excluded.distinct())
    }

  @Test
  fun track_beforeTheNotice_touchesNeitherTheDiskNorTheNetwork() =
    runTest {
      val rig = rig(stored = AppSettings())

      rig.track(3)
      rig.foreground.arrive()
      advanceTimeBy(1.minutes)
      rig.foreground.leave()
      runCurrent()

      assertEquals(0, rig.segments.writes)
      assertEquals(0, rig.segments.lists)
      assertTrue(rig.sender.bodies.isEmpty())
      assertNull(rig.status.id)
      assertEquals(3, rig.status.queued)
    }

  @Test
  fun markNoticeShown_releasesWhatWaited() =
    runTest {
      val rig = rig(stored = AppSettings())
      rig.track(3)
      runCurrent()

      rig.pipeline.markNoticeShown()
      runCurrent()

      assertEquals(3, rig.segments.events.size)
    }

  @Test
  fun setOnFalse_beforeTheNotice_dropsWhatWaited() =
    runTest {
      val rig = rig(stored = AppSettings())
      rig.track(3)
      runCurrent()

      rig.pipeline.setOn(false)
      rig.pipeline.markNoticeShown()
      runCurrent()

      assertEquals(0, rig.segments.writes)
      assertEquals(0, rig.status.queued)
      assertTrue(rig.sender.bodies.isEmpty())
    }

  @Test
  fun track_beforeTheNotice_keepsOnlyTheNewestHundred() =
    runTest {
      val rig = rig(stored = AppSettings())

      repeat(PipelineLimits.BeforeNotice + 5) {
        rig.track()
        runCurrent()
      }

      assertEquals(PipelineLimits.BeforeNotice, rig.status.queued)
      assertEquals(5, rig.status.dropped)
    }

  @Test
  fun track_withTheSwitchOff_recordsNothingAndReadsNothing() =
    runTest {
      val rig = rig(stored = AppSettings(usageCounts = false, usageCountsNoticeShown = true))

      rig.track(3)
      rig.foreground.arrive()
      advanceTimeBy(1.minutes)
      rig.foreground.leave()
      runCurrent()

      assertEquals(0, rig.segments.writes)
      assertEquals(0, rig.segments.lists)
      assertEquals(0, rig.segments.clears)
      assertTrue(rig.sender.bodies.isEmpty())
      assertTrue(rig.sender.erased.isEmpty())
    }

  @Test
  fun track_inADebugBuild_recordsNothingUntilTheInternalSwitchIsOn() =
    runTest {
      val rig = rig(debugBuild = true)

      rig.track()
      runCurrent()
      assertEquals(0, rig.segments.writes)

      rig.pipeline.setInDebugBuilds(true)
      runCurrent()
      rig.track()
      runCurrent()

      assertEquals(1, rig.segments.events.size)
      assertTrue(
        rig.segments.stored.values
          .single()
          .head.debug,
      )
    }

  @Test
  fun track_inAnAutomationRun_recordsNothing() =
    runTest {
      val rig = rig()

      rig.pipeline.setAutomation(true)
      runCurrent()
      rig.track()
      runCurrent()

      assertEquals(0, rig.segments.events.size)
      // The switch itself is still on: nothing is erased.
      assertTrue(rig.sender.erased.isEmpty())
    }

  @Test
  fun setOnFalse_dropsTheQueueErasesAndDeletesTheId() =
    runTest {
      val rig = rig()
      rig.track(2)
      runCurrent()
      val id = checkNotNull(rig.status.id)

      rig.pipeline.setOn(false)
      runCurrent()

      assertTrue(rig.segments.stored.isEmpty())
      assertEquals(listOf(id), rig.sender.erased)
      assertNull(rig.status.id)
      assertTrue(rig.ids.pendingErasures().isEmpty())
      assertEquals(0, rig.status.queued)
    }

  @Test
  fun setOnFalse_duringASend_cancelsIt() =
    runTest {
      val rig = rig()
      rig.sender.gate = CompletableDeferred()
      rig.track()
      rig.foreground.arrive()
      runCurrent()
      rig.foreground.leave()
      runCurrent()
      assertEquals(1, rig.sender.bodies.size)

      rig.pipeline.setOn(false)
      runCurrent()

      assertEquals(1, rig.sender.cancelled)
      assertTrue(rig.segments.stored.isEmpty())
      assertEquals(1, rig.sender.erased.size)
    }

  @Test
  fun setOnTrue_again_makesANewId() =
    runTest {
      val rig = rig()
      rig.track()
      runCurrent()
      val first = rig.status.id

      rig.pipeline.setOn(false)
      runCurrent()
      rig.pipeline.setOn(true)
      runCurrent()
      rig.track()
      runCurrent()

      assertNotEquals(first, checkNotNull(rig.status.id))
    }

  @Test
  fun setOnFalse_whenTheErasureFails_asksOnceMoreAtTheNextLaunch() =
    runTest {
      val persisted = MemoryPersistedFactory()
      val ids = AnalyticsIds(persisted, RecordedBackup())
      val id = ids.id()
      ids.forget()

      // The next launch: the same store, a new pipeline.
      val rig = rig()
      val relaunched = AnalyticsIds(persisted, RecordedBackup())
      assertEquals(setOf(id), relaunched.pendingErasures())
      relaunched.erased(id)
      assertTrue(relaunched.pendingErasures().isEmpty())
      assertTrue(rig.sender.erased.isEmpty())
    }

  @Test
  fun arriving_withAnErasureLeftOver_asksForItOnceInTheRun_andKeepsItUntilConfirmed() =
    runTest {
      val rig = rig()
      rig.sender.eraseSucceeds = false
      rig.track()
      runCurrent()
      val id = checkNotNull(rig.status.id)
      rig.pipeline.setOn(false)
      runCurrent()
      assertEquals(setOf(id), rig.ids.pendingErasures())

      inFront(rig)
      rig.foreground.leave()
      runCurrent()
      inFront(rig)

      // Once when the switch went off and once more after it, in this run.
      assertEquals(listOf(id, id), rig.sender.erased)
      assertEquals(setOf(id), rig.ids.pendingErasures())
    }

  @Test
  fun offOnOff_whileOffline_keepsBothIds_andErasesEachOnceTheServerAnswers() =
    runTest {
      val persisted = MemoryPersistedFactory()
      val offline = Rig(this, persisted = persisted).also { runCurrent() }
      offline.sender.eraseSucceeds = false
      offline.track()
      runCurrent()
      val first = checkNotNull(offline.status.id)
      offline.pipeline.setOn(false)
      runCurrent()
      offline.pipeline.setOn(true)
      runCurrent()
      offline.track()
      runCurrent()
      val second = checkNotNull(offline.status.id)
      offline.pipeline.setOn(false)
      runCurrent()
      assertEquals(setOf(first, second), offline.ids.pendingErasures())

      // The next launch, online: the same store, a new pipeline.
      val online = Rig(this, persisted = persisted).also { runCurrent() }
      inFront(online)
      assertEquals(setOf(first, second), online.sender.erased.toSet())
      assertTrue(online.ids.pendingErasures().isEmpty())

      // A confirmed erasure is not sent again.
      val later = Rig(this, persisted = persisted).also { runCurrent() }
      inFront(later)
      assertTrue(later.sender.erased.isEmpty())
    }

  @Test
  fun setOnFalse_withNoIdEverMade_erasesNothingAndWritesNothing() =
    runTest {
      val rig = rig(stored = AppSettings())

      rig.pipeline.setOn(false)
      runCurrent()

      assertTrue(rig.sender.erased.isEmpty())
      assertTrue(rig.backup.excluded.isEmpty())
    }

  @Test
  fun arriving_sendsWhatAnEarlierRunLeft_afterFiveSeconds() =
    runTest {
      val rig = rig()
      rig.track(2)
      runCurrent()

      rig.foreground.arrive()
      advanceTimeBy(PipelineLimits.AfterArriving - Tick)
      assertTrue(rig.sender.bodies.isEmpty())
      advanceTimeBy(Tick * 2)

      assertEquals(listOf("screen_view", "screen_view"), rig.sent)
      assertTrue(rig.segments.stored.isEmpty())
      assertEquals(2, rig.status.sent)
    }

  @Test
  fun leaving_writesAndThenSends() =
    runTest {
      val rig = rig()
      inFront(rig)
      rig.track(3)
      runCurrent()
      assertEquals(0, rig.segments.writes)

      rig.foreground.leave()
      runCurrent()

      assertEquals(1, rig.segments.writes)
      assertEquals(3, rig.sent.size)
      assertTrue(rig.segments.stored.isEmpty())
    }

  @Test
  fun twentyWaiting_sendsOnlyWhenTheLastSendWasOverAMinuteAgo() =
    runTest {
      val rig = rig()
      inFront(rig)

      rig.track(PipelineLimits.WriteAt)
      runCurrent()
      assertEquals(1, rig.sender.bodies.size)

      rig.track(PipelineLimits.WriteAt)
      runCurrent()
      assertEquals(1, rig.sender.bodies.size)
      assertEquals(PipelineLimits.WriteAt, rig.segments.events.size)

      advanceTimeBy(PipelineLimits.BetweenSends + Tick)
      rig.track(PipelineLimits.WriteAt)
      runCurrent()
      assertEquals(3, rig.sender.bodies.size)
      assertTrue(rig.segments.stored.isEmpty())
    }

  @Test
  fun idle_runsNoTimer() =
    runTest {
      val rig = rig()
      inFront(rig)
      rig.track(3)
      runCurrent()

      advanceTimeBy(2.days)

      assertTrue(rig.sender.bodies.isEmpty())
      assertEquals(0, rig.segments.writes)
    }

  @Test
  fun send_makesOneRequestAtATime() =
    runTest {
      val rig = rig()
      rig.sender.gate = CompletableDeferred()
      rig.track(2)
      runCurrent()

      rig.foreground.arrive()
      runCurrent()
      rig.foreground.leave()
      rig.pipeline.sendNow()
      runCurrent()

      assertEquals(1, rig.sender.bodies.size)

      rig.sender.gate?.complete(Unit)
      runCurrent()

      assertEquals(2, rig.sender.bodies.size)
    }

  private fun TestScope.afterOneAnswer(answer: SendOutcome): Rig {
    val rig = rig(answers = arrayOf(answer))
    rig.track(2)
    runCurrent()
    rig.foreground.arrive()
    runCurrent()
    rig.foreground.leave()
    runCurrent()
    return rig
  }

  @Test
  fun stored_deletesTheSegment() =
    runTest {
      val rig = afterOneAnswer(SendOutcome.Stored)

      assertTrue(rig.segments.stored.isEmpty())
      assertEquals(2, rig.status.sent)
    }

  @Test
  fun refused_dropsTheSegment_andSendsTheNext() =
    runTest {
      val rig = afterOneAnswer(SendOutcome.Refused)

      assertEquals(2, rig.sender.bodies.size)
      assertTrue(rig.segments.stored.isEmpty())
      assertEquals(1, rig.status.sent)
      assertEquals(1, rig.status.dropped)
    }

  @Test
  fun wait_keepsTheSegment_untilRetryAfterHasPassed() =
    runTest {
      val rig = afterOneAnswer(SendOutcome.Wait(seconds = 90))
      assertEquals(2, rig.segments.events.size)

      advanceTimeBy(89.seconds)
      rig.foreground.arrive()
      runCurrent()
      rig.foreground.leave()
      runCurrent()
      assertEquals(1, rig.sender.bodies.size)

      advanceTimeBy(2.seconds)
      rig.foreground.arrive()
      runCurrent()
      rig.foreground.leave()
      runCurrent()
      assertTrue(rig.segments.stored.isEmpty())
    }

  @Test
  fun retired_dropsTheQueue_andSendsNothingMoreThisLaunch() =
    runTest {
      val rig = afterOneAnswer(SendOutcome.Retired)

      assertTrue(rig.segments.stored.isEmpty())
      assertEquals(1, rig.sender.bodies.size)

      rig.track(3)
      advanceTimeBy(1.days)
      rig.foreground.arrive()
      runCurrent()
      rig.foreground.leave()
      runCurrent()

      assertEquals(1, rig.sender.bodies.size)
      assertEquals(0, rig.segments.events.size)
      // The switch is untouched: the server retired the route, the user turned nothing off.
      assertTrue(rig.pipeline.on.value)
      assertTrue(rig.sender.erased.isEmpty())
    }

  @Test
  fun failed_keepsTheSegment_andBacksOff() =
    runTest {
      val rig = afterOneAnswer(SendOutcome.Failed("not the api (200)"))

      assertEquals(2, rig.segments.events.size)
      assertEquals("not the api (200)", rig.status.lastError)
      // A failure starts no loop and no timer.
      advanceTimeBy(1.days)
      assertEquals(1, rig.sender.bodies.size)
    }

  @Test
  fun failed_inARow_waitsThirtySecondsTwoMinutesTenMinutesThenAnHour() =
    runTest {
      val failures = Array<SendOutcome>(6) { SendOutcome.Failed("no network") }
      val rig = rig(answers = failures)
      rig.track()
      runCurrent()

      fun trigger(): Int {
        rig.foreground.arrive()
        runCurrent()
        rig.foreground.leave()
        runCurrent()
        return rig.sender.bodies.size
      }

      fun waits(
        backoff: Duration,
        requestsBefore: Int,
      ) {
        advanceTimeBy(backoff - Tick)
        assertEquals(requestsBefore, trigger(), "sent before $backoff had passed")
        advanceTimeBy(Tick * 2)
        assertEquals(requestsBefore + 1, trigger(), "not sent after $backoff")
      }

      assertEquals(1, trigger())
      waits(30.seconds, requestsBefore = 1)
      waits(2.minutes, requestsBefore = 2)
      waits(10.minutes, requestsBefore = 3)
      waits(1.hours, requestsBefore = 4)
      waits(1.hours, requestsBefore = 5)
    }

  @Test
  fun success_resetsTheBackoff() =
    runTest {
      val rig =
        rig(
          answers =
            arrayOf(
              SendOutcome.Failed("x"),
              SendOutcome.Failed("x"),
              SendOutcome.Stored,
              SendOutcome.Failed("x"),
            ),
        )
      rig.track()
      runCurrent()

      fun trigger() {
        rig.foreground.arrive()
        runCurrent()
        rig.foreground.leave()
        runCurrent()
      }

      trigger()
      advanceTimeBy(31.seconds)
      trigger()
      advanceTimeBy(121.seconds)
      trigger()
      assertTrue(rig.segments.stored.isEmpty())

      rig.track()
      runCurrent()
      trigger()
      assertEquals(4, rig.sender.bodies.size)
      // Back to thirty seconds, not ten minutes.
      advanceTimeBy(31.seconds)
      trigger()
      assertEquals(5, rig.sender.bodies.size)
    }

  @Test
  fun aBatchWhoseAnswerWasLost_isSentAgainWithTheSameIds() =
    runTest {
      val rig = afterOneAnswer(SendOutcome.Failed("timeout"))

      advanceTimeBy(31.seconds)
      rig.foreground.arrive()
      runCurrent()
      rig.foreground.leave()
      runCurrent()

      // The failed segment again, then the one behind it.
      assertEquals(3, rig.sender.bodies.size)
      // All but when it was sent, which the server reads the clock's error from.
      val sent = Regex("\"sent\":\\d+")
      assertEquals(rig.sender.bodies[0].replace(sent, ""), rig.sender.bodies[1].replace(sent, ""))
      assertTrue(rig.sender.bodies[1].contains("\"sent\":${Start + testScheduler.currentTime}"))
    }

  @Test
  fun sendNow_ignoresTheBackoff_andWritesWhatWaits() =
    runTest {
      val rig = afterOneAnswer(SendOutcome.Failed("no network"))
      inFront(rig)
      rig.track()
      runCurrent()

      rig.pipeline.sendNow()
      runCurrent()

      assertTrue(rig.segments.stored.isEmpty())
      assertEquals(3, rig.status.sent)
    }

  @Test
  fun theQueue_holdsNoMoreThanFiveHundredEvents_andTheOldestGoFirst() =
    runTest {
      val rig = rig(answers = Array<SendOutcome>(100) { SendOutcome.Failed("no network") })

      repeat(PipelineLimits.QueuedEvents + 10) {
        rig.pipeline.track(AnalyticsEvent.TrimSaved(startMoved = it < 10, endMoved = false))
        runCurrent()
      }

      assertEquals(PipelineLimits.QueuedEvents, rig.segments.events.size)
      assertEquals(10, rig.status.dropped)
      assertFalse(rig.segments.events.any { it.props.toString().contains("\"start\":true") })
    }

  @Test
  fun theQueue_dropsASegmentOlderThanSevenDays() =
    runTest {
      val rig = rig(answers = arrayOf(SendOutcome.Failed("no network")))
      rig.track()
      runCurrent()

      advanceTimeBy(PipelineLimits.QueuedFor + 1.minutes)
      rig.track()
      runCurrent()
      rig.foreground.arrive()
      runCurrent()
      rig.foreground.leave()
      runCurrent()

      assertEquals(1, rig.status.dropped)
      assertEquals(1, rig.sender.bodies.size)
    }

  @Test
  fun aWriteThatFails_losesItsEventsAndNothingElse() =
    runTest {
      val rig = rig()
      rig.segments.failWrites = true
      rig.track()
      runCurrent()
      rig.segments.failWrites = false

      rig.track()
      runCurrent()

      assertEquals(1, rig.status.dropped)
      assertEquals(1, rig.segments.events.size)
    }

  @Test
  fun moreThanFiftyWaiting_areWrittenAsSegmentsOfFifty() =
    runTest {
      val rig = rig(stored = AppSettings())
      repeat(70) {
        rig.track()
        runCurrent()
      }

      rig.pipeline.markNoticeShown()
      runCurrent()

      assertEquals(
        listOf(50, 20),
        rig.segments.stored.keys
          .map { it.events },
      )
    }
}

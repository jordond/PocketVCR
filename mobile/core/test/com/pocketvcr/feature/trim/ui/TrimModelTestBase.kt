package com.pocketvcr.feature.trim.ui

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.domain.tape.FakePrepareParts
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.tape
import com.pocketvcr.core.platform.files.FakeVideoAccess
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.media.FakeTapeCopies
import com.pocketvcr.core.platform.media.FakeTapePlayer
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.core.platform.media.held
import com.pocketvcr.feature.library.domain.DefaultTapeAvailability
import com.pocketvcr.feature.trim.domain.DefaultTrimOpening
import com.pocketvcr.feature.trim.ui.TrimModel.Event
import com.pocketvcr.ui.navigation.TrimOrigin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
internal abstract class TrimModelTestBase {
  internal val dispatcher = StandardTestDispatcher()
  internal val repository = FakeTapeRepository()
  internal val prepare = FakePrepareParts()
  internal val copies = FakeTapeCopies()
  internal val prober = FakeVideoProber()
  internal val access = FakeVideoAccess()
  internal val downloads = FakeVideoDownloads()
  internal val player = FakeTapePlayer(duration = FourMinutes).apply { honoursTick = true }

  @BeforeTest
  fun setUp() {
    Dispatchers.setMain(dispatcher)
    prepare.holding = { part -> copies.held(part, prober, downloads) }
  }

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  internal fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  /** What the prober says of every video: [length] long, a 1080p picture. */
  internal fun probes(length: Duration) {
    prober.outcome = ProbeOutcome.Playable(info(length))
  }

  internal fun info(length: Duration) = VideoInfo(length, IntSize(1920, 1080), 30f)

  /** Puts a tape of [count] videos, each [length] long, on the shelf. The probe says the same length and every video has its copy. */
  internal suspend fun shelve(
    count: Int = 1,
    length: Duration = FourMinutes,
    copied: Boolean = true,
  ): Tape {
    val made = tape(*Array(count) { VideoRef.File("video-$it.mp4") }, length = length)
    repository.restore(made)
    probes(length)
    if (copied) made.parts.forEach { copies.store(it.video, info(length)) }
    return made
  }

  internal fun opening() = DefaultTrimOpening(repository, prepare, prober, DefaultTapeAvailability(access))

  internal fun TestScope.open(
    made: Tape,
    index: Int = 0,
    at: Duration? = null,
    origin: TrimOrigin = TrimOrigin.Shelf,
  ): TrimModel =
    TrimModel(repository, opening(), TapePlayerFactory { player }, NoAnalytics).also {
      it.open(made.id, made.parts[index].id, at, origin)
      runCurrent()
    }

  internal fun TestScope.eventsOf(model: TrimModel): List<Event> {
    val events = mutableListOf<Event>()
    backgroundScope.launch {
      model.events.collect { pending ->
        pending.forEach { event ->
          events += event
          model.handle(event)
        }
      }
    }
    runCurrent()
    return events
  }

  internal fun TrimModel.draft() = state.value.draft

  internal fun part(
    made: Tape,
    index: Int = 0,
  ): TapePart = repository.current.first { it.id == made.id }.parts[index]

  internal fun missingPart() = PartId("nothing")

  companion object {
    val FourMinutes = 4.minutes
    val Frame = 1.seconds / 30
  }
}

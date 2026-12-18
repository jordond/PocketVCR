package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.analytics.NoAnalytics
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.domain.tape.play.DefaultTapeAvailability
import com.pocketvcr.core.domain.tape.prepare.FakePrepareParts
import com.pocketvcr.core.domain.trim.DefaultTrimOpening
import com.pocketvcr.core.domain.trim.TrimOpening
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.FakeTapePlayer
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.media.copies.held
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.feature.trim.ui.TrimModel.Event
import com.pocketvcr.navigation.TrimOrigin
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.videoInfo
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal abstract class TrimModelTestBase : ModelTest() {
  internal val repository = FakeTapeRepository()
  internal val prepare = FakePrepareParts()
  internal val copies = FakeTapeCopies()
  internal val prober = FakeVideoProber()
  internal val access = FakeVideoAccess()

  // Holds no copy, so a video these tests put in `access.gone` has none left and is gone.
  private val goneCopies = FakeTapeCopies()
  internal val downloads = FakeVideoDownloads()
  internal val player = FakeTapePlayer(duration = FourMinutes).apply { honoursTick = true }

  init {
    prepare.holding = { part -> copies.held(part, prober, downloads) }
  }

  internal fun probes(length: Duration) {
    prober.outcome = ProbeOutcome.Playable(info(length))
  }

  internal fun info(length: Duration) = videoInfo(length)

  /**
   * The probe says the same length, and every video has its copy.
   */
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

  internal fun opening() = DefaultTrimOpening(repository, prepare, prober, DefaultTapeAvailability(access, goneCopies))

  internal fun TestScope.open(
    made: Tape,
    index: Int = 0,
    at: Duration? = null,
    origin: TrimOrigin = TrimOrigin.Shelf,
    tapes: TapeRepository = repository,
    trimOpening: TrimOpening = opening(),
    analytics: Analytics = NoAnalytics,
  ): TrimModel =
    TrimModel(
      made.id,
      made.parts[index].id,
      at,
      origin,
      tapes,
      trimOpening,
      TapePlayerFactory { player },
      analytics,
    ).also { runCurrent() }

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

package com.pocketvcr.feature.deck.domain

import com.pocketvcr.core.domain.deck.DeckButton
import com.pocketvcr.core.domain.deck.DeckEvent
import com.pocketvcr.core.domain.deck.DeckSettings
import com.pocketvcr.core.domain.deck.DeckTimings
import com.pocketvcr.core.domain.deck.Direction
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.wholeVideo
import com.pocketvcr.core.platform.media.FakeTapePlayer
import com.pocketvcr.core.platform.media.TapeEdge
import com.pocketvcr.core.platform.media.TapePlayerEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
abstract class DefaultDeckTestBase {
  internal companion object {
    val Video = VideoRef.File("tape.mp4")
    val TapeLength = 10.minutes
    val OneVideo = listOf(PartToPlay.original(wholeVideo(PartId("p"), Video, TapeLength)))
    val Frame = PictureRatio(16, 9)
    val Timings = DeckTimings()

    /** Longer than any single transition, shorter than the pause timeout. */
    val Settle = 8.seconds
  }

  internal class Rig(
    scope: TestScope,
    var settings: DeckSettings = DeckSettings(),
    val player: FakeTapePlayer = FakeTapePlayer(duration = TapeLength),
  ) {
    val deck = DefaultDeck(player, scope.backgroundScope, scope.testScheduler.timeSource, Timings) { settings }
    val events = mutableListOf<DeckEvent>()

    init {
      scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) { deck.events.toList(events) }
    }

    val transport: Transport
      get() = deck.state.value.transport
  }

  internal suspend fun TestScope.loaded(
    settings: DeckSettings = DeckSettings(autoPlay = false),
    player: FakeTapePlayer = FakeTapePlayer(duration = TapeLength),
    parts: List<PartToPlay> = OneVideo,
    startAt: Int = 0,
    holdPlay: Boolean = false,
  ): Rig {
    val rig = Rig(this, settings, player)
    val inserting = async { rig.deck.insert(parts, Frame, VhsLook(), startAt, holdPlay) }
    advanceTimeBy(Settle)
    assertNull(inserting.await())
    return rig
  }

  internal fun TestScope.settle(time: Duration = Settle) {
    advanceTimeBy(time)
    runCurrent()
  }
}

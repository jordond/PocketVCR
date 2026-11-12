package app.bekindrewind.feature.deck.domain

import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.domain.deck.DeckSettings
import app.bekindrewind.core.domain.deck.DeckTimings
import app.bekindrewind.core.domain.deck.Direction
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.FakeTapePlayer
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.TapeEdge
import app.bekindrewind.core.platform.media.TapePlayerEvent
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
    val Timings = DeckTimings()

    /** Longer than any single transition, shorter than the pause timeout. */
    val Settle = 5.seconds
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
  ): Rig {
    val rig = Rig(this, settings, player)
    val inserting = async { rig.deck.insert(Video, VhsLook()) }
    advanceTimeBy(Settle)
    assertNull(inserting.await())
    return rig
  }

  internal fun TestScope.settle(time: Duration = Settle) {
    advanceTimeBy(time)
    runCurrent()
  }
}

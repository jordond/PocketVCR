package com.pocketvcr.feature.deck.ui

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.deck.DeckButton
import com.pocketvcr.core.domain.deck.DeckSession
import com.pocketvcr.core.domain.deck.FakeDeck
import com.pocketvcr.core.domain.deck.FakeDeck.Call
import com.pocketvcr.core.domain.deck.FakeDeckFeedback
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.media.FakeLabelPictures
import com.pocketvcr.core.platform.media.FakeTapeCopies
import com.pocketvcr.core.platform.media.FakeTapePlayer
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.ui.navigation.PlayerEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource

internal val Video = VideoRef.File("tape.mp4")
internal val TapeLength = 10.minutes
internal val Playable =
  ProbeOutcome.Playable(VideoInfo(duration = TapeLength, displaySize = IntSize(1920, 1080), frameRate = 30f))
internal val Tick = 1.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
abstract class PlayerModelTestBase {
  internal val dispatcher = StandardTestDispatcher()
  internal val deck = FakeDeck()
  internal val player = FakeTapePlayer(duration = TapeLength)
  internal val prober = FakeVideoProber(Playable)
  internal val settings = FakeSettingsRepository()
  internal val repository = FakeTapeRepository()
  internal val copies = FakeTapeCopies()
  internal val downloads = FakeVideoDownloads()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  internal fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  internal val exports = FakeExportSession()
  internal val membership = FakeMembershipRepository(Standing(hasCard = true))
  internal val feedback = FakeDeckFeedback()
  internal var seed = 1984
  internal val clock = TestTimeSource()

  internal fun TestScope.newModel(): PlayerModel =
    PlayerModel(prober, {
      DeckSession(deck, player)
    }, settings, repository, this, { seed }, exports, feedback, copies, downloads, clock, membership)

  /** The tape has [look] unless it is null, which is a tape never played. */
  internal suspend fun TestScope.model(
    look: VhsLook? = VhsLook(),
    entry: PlayerEntry = PlayerEntry.FromShelf,
  ): PlayerModel {
    val id = repository.add(Video, TapeLength).id
    if (look != null) repository.setLook(id, look)
    return newModel().also {
      it.insert(id, entry)
      runCurrent()
    }
  }

  internal val stored: Tape
    get() = repository.current.single()

  internal fun TestScope.become(
    transport: Transport,
    pending: DeckButton? = null,
  ) {
    deck.become(transport, pending)
    runCurrent()
  }

  internal val pressed: List<DeckButton>
    get() = deck.calls.filterIsInstance<Call.Pressed>().map { it.button }
}

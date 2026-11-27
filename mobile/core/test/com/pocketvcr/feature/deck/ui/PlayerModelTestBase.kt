package com.pocketvcr.feature.deck.ui

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.analytics.FakeAnalytics
import com.pocketvcr.core.domain.app.AppPlatform
import com.pocketvcr.core.domain.deck.DeckButton
import com.pocketvcr.core.domain.deck.DeckSession
import com.pocketvcr.core.domain.deck.FakeDeck
import com.pocketvcr.core.domain.deck.FakeDeck.Call
import com.pocketvcr.core.domain.deck.FakeDeckFeedback
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.export.FakeExportActivity
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.domain.tape.FakePrepareParts
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.app.FakeAppInfo
import com.pocketvcr.core.platform.background.FakeExportBackground
import com.pocketvcr.core.platform.crash.FakeCrashReporter
import com.pocketvcr.core.platform.files.FakeVideoAccess
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.FakeLabelPictures
import com.pocketvcr.core.platform.media.FakePartPictures
import com.pocketvcr.core.platform.media.FakeTapeCopies
import com.pocketvcr.core.platform.media.FakeTapePlayer
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.PartPictures
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.feature.deck.domain.DefaultInsertTape
import com.pocketvcr.feature.deck.domain.DefaultSourceParts
import com.pocketvcr.feature.library.domain.DefaultPrepareParts
import com.pocketvcr.feature.library.domain.DefaultPrepareVideo
import com.pocketvcr.feature.library.domain.DefaultSettleFrame
import com.pocketvcr.feature.library.domain.DefaultTapeAvailability
import com.pocketvcr.feature.library.domain.queueOf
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
  internal val access = FakeVideoAccess()

  /**
   * What the model reads as the queue's list, which a test sets by hand: the rows' progress and
   * failed adds are the queue's own state, and the real queue cannot be made to hold them. The
   * copies the player asks for go to [queue], the real one, unless a test says otherwise.
   */
  internal val prepare = FakePrepareParts()
  private val background = FakeExportBackground()

  /** The real queue that makes the copies, as the player asks it, over the fakes of what it touches. */
  internal lateinit var queue: DefaultPrepareParts
  internal val pictures = FakePartPictures()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  /** The queue is up before the tape is on the shelf, as it is when the app has been running, so it finds nothing to adopt. */
  internal fun test(body: suspend TestScope.() -> Unit) =
    runTest(dispatcher) {
      queue =
        queueOf(
          DefaultPrepareVideo(repository, downloads, prober, copies, FakeExportActivity(), background),
          repository,
          copies,
          prober,
          background,
          backgroundScope,
          downloads = downloads,
        )
      runCurrent()
      body()
    }

  internal val exports = FakeExportSession()
  internal val membership = FakeMembershipRepository(Standing(hasCard = true))
  internal val feedback = FakeDeckFeedback()
  internal var seed = 1984
  internal val clock = TestTimeSource()
  internal val crashReporter = FakeCrashReporter()
  internal val analytics = FakeAnalytics()

  internal fun TestScope.newModel(
    partPictures: PartPictures = pictures,
    copying: PrepareParts = queue,
    opensOnLogo: Boolean = false,
  ): PlayerModel =
    PlayerModel(
      sessions = { DeckSession(deck, player) },
      settings = settings,
      repository = repository,
      appScope = this,
      seeds = { seed },
      exports = exports,
      feedback = feedback,
      timeSource = clock,
      membership = membership,
      prepare = prepare,
      pictures = partPictures,
      insertTape =
        DefaultInsertTape(
          repository = repository,
          sources = DefaultSourceParts(prober, downloads, copies, copying, DefaultTapeAvailability(access)),
          settleFrame = DefaultSettleFrame(repository, prober, downloads),
          appScope = this,
        ),
      crashReporter = crashReporter,
      appInfo = FakeAppInfo(platform = if (opensOnLogo) AppPlatform.Web else AppPlatform.Android),
      analytics = analytics,
    )

  /** The tape has [look] unless it is null, which is a tape never played. */
  internal suspend fun TestScope.model(look: VhsLook? = VhsLook()): PlayerModel {
    val id = repository.addVideo(Video, TapeLength).id
    if (look != null) repository.setLook(id, look)
    return newModel().also {
      it.insert(id)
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

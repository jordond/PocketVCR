package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.deck.DeckSession
import com.pocketvcr.core.domain.deck.DefaultInsertTape
import com.pocketvcr.core.domain.deck.FakeDeck
import com.pocketvcr.core.domain.deck.FakeDeck.Call
import com.pocketvcr.core.domain.deck.FakeDeckFeedback
import com.pocketvcr.core.domain.deck.InsertTape
import com.pocketvcr.core.domain.export.FakeExportActivity
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.membership.GateRequests
import com.pocketvcr.core.domain.tape.play.DefaultResolvePlayback
import com.pocketvcr.core.domain.tape.play.DefaultSettleFrame
import com.pocketvcr.core.domain.tape.play.DefaultTapeAvailability
import com.pocketvcr.core.domain.tape.play.MarkPlayed
import com.pocketvcr.core.domain.tape.prepare.DefaultPrepareParts
import com.pocketvcr.core.domain.tape.prepare.DefaultPrepareVideo
import com.pocketvcr.core.domain.tape.prepare.FakePrepareParts
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.domain.tape.prepare.queueOf
import com.pocketvcr.core.model.app.AppPlatform
import com.pocketvcr.core.model.deck.DeckButton
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.app.FakeAppInfo
import com.pocketvcr.core.platform.background.FakeBackgroundCovers
import com.pocketvcr.core.platform.crash.FakeCrashReporter
import com.pocketvcr.core.platform.media.FakeTapePlayer
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.media.pictures.FakePartPictures
import com.pocketvcr.core.platform.media.pictures.PartPictures
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.navigation.PlayerEntry
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.playable
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource

internal val TapeVideo = VideoRef.File("tape.mp4")
internal val TapeLength = 10.minutes
internal val PlayableProbe =
  playable(TapeLength)
internal val OneTick = 1.milliseconds

/**
 * For a player whose load is never run, or that is to find nothing.
 */
internal val NoTape = TapeId("missing")

abstract class PlayerModelTestBase : ModelTest() {
  internal val deck = FakeDeck()
  internal val player = FakeTapePlayer(duration = TapeLength)
  internal val prober = FakeVideoProber(PlayableProbe)
  internal val settings = FakeSettingsRepository()
  internal val repository = FakeTapeRepository()
  internal val copies = FakeTapeCopies()
  internal val downloads = FakeVideoDownloads()
  internal val access = FakeVideoAccess()

  // Holds no copy, so a video these tests put in `access.gone` has none left and is gone.
  private val goneCopies = FakeTapeCopies()

  /**
   * Stands in for the queue's list as the model reads it. A test sets it by hand: the rows' progress and failed adds
   * are the queue's own state, and the real queue cannot be made to hold them. The copies the player asks for go to
   * [queue], the real one, unless a test says otherwise.
   */
  internal val prepare = FakePrepareParts()
  private val background = FakeBackgroundCovers()

  internal lateinit var queue: DefaultPrepareParts
  internal val pictures = FakePartPictures()

  /**
   * Up before the tape is on the shelf, as when the app has been running, so it finds nothing to adopt.
   */
  override fun test(body: suspend TestScope.() -> Unit) =
    super.test {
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
  internal val gates = GateRequests()

  internal fun TestScope.newModel(
    tape: TapeId,
    entry: PlayerEntry = PlayerEntry.FromShelf,
    partPictures: PartPictures = pictures,
    copying: PrepareParts = queue,
    opensOnLogo: Boolean = false,
    sessionDeck: Deck = deck,
    insert: InsertTape? = null,
  ): PlayerModel =
    PlayerModel(
      tape = tape,
      entry = entry,
      sessions = { DeckSession(sessionDeck, player) },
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
        insert ?: DefaultInsertTape(
          repository = repository,
          resolvePlayback =
            DefaultResolvePlayback(
              prober,
              downloads,
              copies,
              copying,
              DefaultTapeAvailability(access, goneCopies),
            ),
          settleFrame = DefaultSettleFrame(repository, prober, downloads),
          appScope = this,
        ),
      crashReporter = crashReporter,
      appInfo = FakeAppInfo(platform = if (opensOnLogo) AppPlatform.Web else AppPlatform.Android),
      analytics = PlayerAnalytics(analytics, clock),
      markPlayed = MarkPlayed(repository),
      gates = gates,
    )

  /**
   * A null [look] is a tape never played.
   */
  internal suspend fun TestScope.model(look: VhsLook? = VhsLook()): PlayerModel {
    val id = repository.addVideo(TapeVideo, TapeLength).id
    if (look != null) repository.setLook(id, look)
    return newModel(id).also {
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

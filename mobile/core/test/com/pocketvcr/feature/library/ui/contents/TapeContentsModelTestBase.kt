package com.pocketvcr.feature.library.ui.contents

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.analytics.NoAnalytics
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.VideosOnOffer
import com.pocketvcr.core.domain.tape.DefaultReplaceVideo
import com.pocketvcr.core.domain.tape.add.DefaultPartRemovals
import com.pocketvcr.core.domain.tape.add.NewPartReader
import com.pocketvcr.core.domain.tape.add.PartRemovals
import com.pocketvcr.core.domain.tape.play.DefaultTapeAvailability
import com.pocketvcr.core.domain.tape.play.FakeFitParts
import com.pocketvcr.core.domain.tape.prepare.FakePrepareParts
import com.pocketvcr.core.domain.tape.sleeve.FakeTapeLabels
import com.pocketvcr.core.domain.trim.DefaultTrimOpening
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.RemovedPart
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.asLabelOrigin
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.FakeTapePlayer
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.media.copies.held
import com.pocketvcr.core.platform.media.metadata.FakeRecordedDateReader
import com.pocketvcr.core.platform.media.pictures.FakePartPictures
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.core.platform.video.FakeVideoIdentity
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.videoInfo
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlin.time.Duration.Companion.minutes

internal abstract class TapeContentsModelTestBase : ModelTest() {
  internal val repository = FakeTapeRepository()
  internal val access = FakeVideoAccess()
  internal val fit = FakeFitParts()
  internal val prepare = FakePrepareParts()
  internal val pictures = FakePartPictures()
  internal val labels = FakeTapeLabels(repository = repository)
  internal val member = FakeMembershipRepository(Standing(hasCard = true))
  internal val copies = FakeTapeCopies()
  internal val prober = FakeVideoProber()
  internal val downloads = FakeVideoDownloads()
  internal val player = FakeTapePlayer(duration = 1.minutes)

  /**
   * Gives every video of [made] a copy that plays and a probe of its length, so it can be trimmed.
   */
  internal suspend fun trimmable(made: Tape) {
    val info = videoInfo(made.parts.first().sourceLength)
    prepare.holding = { part -> copies.held(part, prober, downloads) }
    prober.outcome = ProbeOutcome.Playable(info)
    made.parts.forEach { copies.store(it.video, info) }
  }

  private fun videos(count: Int) = Array(count) { VideoRef.File("video-$it.mp4") }

  internal suspend fun shelve(
    count: Int,
    id: String = "tape",
    labelled: Boolean = true,
  ): Tape {
    val unlabelled = tape(*videos(count), id = id)
    val made = if (labelled) unlabelled.copy(labelOrigin = unlabelled.parts.first().asLabelOrigin()) else unlabelled
    repository.restore(made)
    return made
  }

  internal fun TestScope.open(
    made: Tape,
    membership: FakeMembershipRepository = member,
    tapes: TapeRepository = repository,
    removals: PartRemovals = DefaultPartRemovals(repository, prepare, backgroundScope, VideosOnOffer()),
    analytics: Analytics = NoAnalytics,
  ): TapeContentsModel =
    TapeContentsModel(
      made.id,
      tapes,
      DefaultTapeAvailability(access, copies),
      fit,
      prepare,
      pictures,
      labels,
      removals,
      analytics,
      DefaultTrimOpening(tapes, prepare, prober, DefaultTapeAvailability(access, copies)),
      TapePlayerFactory { player },
      DefaultReplaceVideo(
        tapes,
        NewPartReader(prober, FakeRecordedDateReader(), downloads),
        FakeVideoIdentity(),
        prepare,
        labels,
        pictures,
        backgroundScope,
        VideosOnOffer(),
      ),
    ).also { runCurrent() }

  /**
   * Gives the events and each offer as it appeared in the state, which is what the screen shows. An
   * offer renewed without changing is not shown again.
   */
  internal fun TestScope.eventsOf(model: TapeContentsModel): List<Any> {
    val seen = mutableListOf<Any>()
    // As HandleEvents does: each pending event is taken once and then handled, which removes it.
    backgroundScope.launch {
      model.events.collect { pending ->
        pending.forEach { event ->
          seen += event
          model.handle(event)
        }
      }
    }
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      var last = ContentsOffers()
      model.state.map { it.offers }.distinctUntilChanged().collect { offers ->
        offers.moved?.takeIf { it != last.moved }?.let { seen += ShownOffer.Moved(it) }
        offers.takenOff.takeIf { it.isNotEmpty() && it != last.takenOff }?.let { seen += ShownOffer.TakenOff(it) }
        offers.label?.takeIf { it != last.label }?.let { seen += ShownOffer.Label(it) }
        last = offers
      }
    }
    runCurrent()
    return seen
  }

  internal fun leave(model: TapeContentsModel) {
    val store = ViewModelStore()
    ViewModelProvider.create(store, viewModelFactory { initializer { model } })[TapeContentsModel::class]
    store.clear()
  }

  internal fun TapeContentsModel.order() = state.value.rows.map { it.id }

  internal fun parts(made: Tape) = made.parts.map { it.id }
}

internal sealed interface ShownOffer {
  data class Moved(
    val previous: List<PartId>,
  ) : ShownOffer

  data class TakenOff(
    val removed: List<RemovedPart>,
  ) : ShownOffer

  data class Label(
    val offer: LabelOffer,
  ) : ShownOffer
}

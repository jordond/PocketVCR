package com.pocketvcr.feature.library.ui.contents

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.tape.FakeFitParts
import com.pocketvcr.core.domain.tape.FakePrepareParts
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.RemovedPart
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.asLabelSource
import com.pocketvcr.core.domain.tape.tape
import com.pocketvcr.core.platform.files.FakeVideoAccess
import com.pocketvcr.core.platform.media.FakePartPictures
import com.pocketvcr.core.platform.media.FakeTapeLabels
import com.pocketvcr.feature.library.domain.DefaultPartRemovals
import com.pocketvcr.feature.library.domain.DefaultTapeAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest

@OptIn(ExperimentalCoroutinesApi::class)
internal abstract class TapeContentsModelTestBase {
  internal val dispatcher = StandardTestDispatcher()
  internal val repository = FakeTapeRepository()
  internal val access = FakeVideoAccess()
  internal val fit = FakeFitParts()
  internal val prepare = FakePrepareParts()
  internal val pictures = FakePartPictures()
  internal val labels = FakeTapeLabels(repository = repository)
  internal val member = FakeMembershipRepository(Standing(hasCard = true))

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  internal fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private fun videos(count: Int) = Array(count) { VideoRef.File("video-$it.mp4") }

  /**
   * Puts a tape of [count] videos, each a minute long, on the shelf. Its label's picture is of its
   * first video unless it is not [labelled].
   */
  internal suspend fun shelve(
    count: Int,
    id: String = "tape",
    labelled: Boolean = true,
  ): Tape {
    val unlabelled = tape(*videos(count), id = id)
    val made = if (labelled) unlabelled.copy(labelSource = unlabelled.parts.first().asLabelSource()) else unlabelled
    repository.restore(made)
    return made
  }

  internal fun TestScope.open(
    made: Tape,
    membership: FakeMembershipRepository = member,
  ): TapeContentsModel =
    TapeContentsModel(
      repository,
      DefaultTapeAvailability(access),
      fit,
      prepare,
      pictures,
      membership,
      labels,
      DefaultPartRemovals(repository, prepare, backgroundScope),
      NoAnalytics,
    ).also {
      it.open(made.id)
      runCurrent()
    }

  /**
   * The Model's events as they came, and with them each offer as it appeared in the state, which is
   * what the screen shows of it. An offer that is renewed without changing is not shown again.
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
        offers.moved?.takeIf { it != last.moved }?.let { seen += Shown.Moved(it) }
        offers.takenOff.takeIf { it.isNotEmpty() && it != last.takenOff }?.let { seen += Shown.TakenOff(it) }
        offers.label?.takeIf { it != last.label }?.let { seen += Shown.Label(it) }
        last = offers
      }
    }
    runCurrent()
    return seen
  }

  /** Leaves the screen for good, as the back stack does: the store that holds the Model is cleared. */
  internal fun leave(model: TapeContentsModel) {
    val store = ViewModelStore()
    ViewModelProvider.create(store, viewModelFactory { initializer { model } })[TapeContentsModel::class]
    store.clear()
  }

  internal fun TapeContentsModel.order() = state.value.rows.map { it.id }

  internal fun parts(made: Tape) = made.parts.map { it.id }
}

/** An offer as the screen shows it, from the Model's state. */
internal sealed interface Shown {
  data class Moved(
    val previous: List<PartId>,
  ) : Shown

  data class TakenOff(
    val removed: List<RemovedPart>,
  ) : Shown

  data class Label(
    val offer: LabelOffer,
  ) : Shown
}

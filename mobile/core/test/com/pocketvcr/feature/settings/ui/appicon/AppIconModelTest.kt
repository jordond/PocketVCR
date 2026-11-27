package com.pocketvcr.feature.settings.ui.appicon

import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.appicon.AppIcon
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.platform.appicon.FakeAppIconSwitcher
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AppIconModelTest {
  private val dispatcher = StandardTestDispatcher()
  private var switcher = FakeAppIconSwitcher()
  private val exports = FakeExportSession()
  private val membership = FakeMembershipRepository(Standing(hasCard = true))

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private fun TestScope.model(): AppIconModel =
    AppIconModel(switcher, exports, membership, NoAnalytics).also {
      runCurrent()
    }

  private fun TestScope.eventsOf(model: AppIconModel): List<AppIconModel.Event> {
    val events = mutableListOf<AppIconModel.Event>()
    backgroundScope.launch { model.events.collect { events += it } }
    return events
  }

  private fun running() = ExportState.Running(TapeId("tape-0"), fraction = 0.3f, remaining = null)

  @Test
  fun state_whenOpened_showsTheIconTheSystemReports() =
    test {
      switcher = FakeAppIconSwitcher(showing = AppIcon.Stripes)

      val state = model().state.value

      assertEquals(AppIcon.Stripes, state.current)
      assertEquals(AppIcon.Stripes, state.checked)
      assertFalse(state.applyShown)
    }

  @Test
  fun select_anotherIcon_selectsItWithoutSwitching() =
    test {
      val model = model()

      model.select(AppIcon.LateNight)
      runCurrent()

      assertEquals(AppIcon.LateNight, model.state.value.checked)
      assertEquals(AppIcon.Rental, model.state.value.current)
      assertTrue(model.state.value.applyShown)
      assertTrue(switcher.switches.isEmpty())
    }

  @Test
  fun select_theIconInUse_hidesApply() =
    test {
      val model = model()
      model.select(AppIcon.LateNight)

      model.select(AppIcon.Rental)

      assertFalse(model.state.value.applyShown)
      assertEquals(AppIcon.Rental, model.state.value.checked)
    }

  @Test
  fun apply_whereTheAppStaysOpen_switchesAtOnce() =
    test {
      val model = model()
      model.select(AppIcon.BlueScreen)

      model.apply()
      runCurrent()

      assertEquals(listOf(AppIcon.BlueScreen), switcher.switches)
      assertEquals(AppIcon.BlueScreen, model.state.value.current)
      assertFalse(model.state.value.applyShown)
      assertFalse(model.state.value.busy)
      assertNull(model.state.value.warning)
    }

  @Test
  fun apply_whereTheAppWillClose_asksFirst() =
    test {
      switcher = FakeAppIconSwitcher(closesApp = true)
      val model = model()
      model.select(AppIcon.StaffPick)

      model.apply()
      runCurrent()

      assertEquals(AppIcon.StaffPick, model.state.value.warning)
      assertTrue(switcher.switches.isEmpty())
    }

  @Test
  fun confirmApply_afterTheWarning_switches() =
    test {
      switcher = FakeAppIconSwitcher(closesApp = true)
      val model = model()
      model.select(AppIcon.StaffPick)
      model.apply()
      runCurrent()

      model.confirmApply()
      runCurrent()

      assertEquals(listOf(AppIcon.StaffPick), switcher.switches)
      assertEquals(AppIcon.StaffPick, model.state.value.current)
      assertNull(model.state.value.warning)
    }

  @Test
  fun dismissWarning_afterTheWarning_keepsTheIconAndTheSelection() =
    test {
      switcher = FakeAppIconSwitcher(closesApp = true)
      val model = model()
      model.select(AppIcon.StaffPick)
      model.apply()
      runCurrent()

      model.dismissWarning()
      runCurrent()

      assertTrue(switcher.switches.isEmpty())
      assertNull(model.state.value.warning)
      assertEquals(AppIcon.StaffPick, model.state.value.selected)
    }

  @Test
  fun apply_whileAnExportRuns_isDisabledAndDoesNothing() =
    test {
      exports.current.value = running()
      val model = model()
      model.select(AppIcon.Stripes)

      assertTrue(model.state.value.applyShown)
      assertFalse(model.state.value.applyEnabled)
      model.apply()
      runCurrent()

      assertTrue(switcher.switches.isEmpty())
      assertNull(model.state.value.warning)
    }

  @Test
  fun confirmApply_exportStartedWhileTheWarningWasOpen_doesNotSwitch() =
    test {
      switcher = FakeAppIconSwitcher(closesApp = true)
      val model = model()
      model.select(AppIcon.Stripes)
      model.apply()
      runCurrent()

      exports.current.value = running()
      runCurrent()
      model.confirmApply()
      runCurrent()

      assertTrue(switcher.switches.isEmpty())
      assertNull(model.state.value.warning)
    }

  @Test
  fun apply_theSwitchFails_keepsTheSelectionAndSaysSo() =
    test {
      switcher = FakeAppIconSwitcher(fails = true)
      val model = model()
      val events = eventsOf(model)
      model.select(AppIcon.BlankTape)

      model.apply()
      runCurrent()

      assertEquals(AppIcon.Rental, model.state.value.current)
      assertEquals(AppIcon.BlankTape, model.state.value.selected)
      assertFalse(model.state.value.busy)
      assertTrue(AppIconModel.Event.Failed in events)
    }

  @Test
  fun state_whereALauncherMayDropTheShortcut_saysSo() =
    test {
      switcher = FakeAppIconSwitcher(mayDropHomeShortcut = true)

      assertTrue(model().state.value.mayDropHomeShortcut)
    }

  @Test
  fun locked_forAGuest_isEveryIconButRental() =
    test {
      membership.standing.value = Standing()

      assertEquals(AppIcon.entries.toSet() - AppIcon.Rental, model().state.value.locked)
    }

  @Test
  fun locked_forAMember_isEmpty() =
    test {
      assertTrue(
        model()
          .state.value.locked
          .isEmpty(),
      )
    }

  @Test
  fun select_aLockedIcon_selectsItAndOffersTheCard() =
    test {
      membership.standing.value = Standing()
      val model = model()

      model.select(AppIcon.Stripes)

      assertEquals(AppIcon.Stripes, model.state.value.checked)
      assertTrue(model.state.value.selectedLocked)
      assertTrue(model.state.value.applyEnabled)
    }

  @Test
  fun apply_aLockedIcon_opensTheGateAndSwitchesNothing() =
    test {
      membership.standing.value = Standing()
      val model = model()
      val events = eventsOf(model)
      model.select(AppIcon.Stripes)

      model.apply()
      runCurrent()

      assertEquals(listOf<AppIconModel.Event>(AppIconModel.Event.OpenGate(Gate.Icons)), events)
      assertTrue(switcher.switches.isEmpty())
      assertFalse(model.state.value.busy)
    }

  @Test
  fun apply_aLockedIconWhileAnExportRuns_stillOpensTheGate() =
    test {
      membership.standing.value = Standing()
      exports.current.value = running()
      val model = model()
      val events = eventsOf(model)
      model.select(AppIcon.Stripes)

      model.apply()
      runCurrent()

      assertEquals(listOf<AppIconModel.Event>(AppIconModel.Event.OpenGate(Gate.Icons)), events)
    }

  @Test
  fun apply_afterJoiningWithALockedIconPicked_switchesToIt() =
    test {
      membership.standing.value = Standing()
      val model = model()
      model.select(AppIcon.Stripes)

      membership.standing.value = Standing(hasCard = true)
      runCurrent()
      model.apply()
      runCurrent()

      assertFalse(model.state.value.selectedLocked)
      assertEquals(listOf(AppIcon.Stripes), switcher.switches)
    }

  @Test
  fun state_aGuestUsingALockedIconAfterARefund_keepsItInUse() =
    test {
      membership.standing.value = Standing()
      switcher = FakeAppIconSwitcher(showing = AppIcon.LateNight)

      val state = model().state.value

      assertEquals(AppIcon.LateNight, state.current)
      assertTrue(switcher.switches.isEmpty())
    }
}

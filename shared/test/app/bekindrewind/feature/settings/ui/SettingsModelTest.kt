package app.bekindrewind.feature.settings.ui

import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import app.bekindrewind.core.domain.export.ExportState
import app.bekindrewind.core.domain.export.FakeExportSession
import app.bekindrewind.core.domain.library.LibraryAccess
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.domain.settings.AppSettings
import app.bekindrewind.core.domain.settings.FakeSettingsRepository
import app.bekindrewind.core.domain.settings.SettingsRepository
import app.bekindrewind.core.domain.tape.FakeTapeRepository
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.app.AppVersion
import app.bekindrewind.core.platform.app.FakeAppInfo
import app.bekindrewind.core.platform.files.FakeVideoLibrary
import app.bekindrewind.core.platform.files.VideoLibraryPermission
import app.bekindrewind.core.platform.haptics.FakeHaptics
import app.bekindrewind.core.platform.sound.FakeSoundEffects
import app.bekindrewind.feature.intro.navigation.IntroRoute
import app.bekindrewind.feature.library.navigation.ShelfRoute
import app.bekindrewind.feature.settings.navigation.LicencesRoute
import app.bekindrewind.ui.navigation.DefaultAppNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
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
import kotlin.time.Duration.Companion.minutes

private val Stored = AppSettings(autoPlay = false, tapeSpeed = TapeSpeed.LP, wear = 0.2f)

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val repository = FakeSettingsRepository(Stored)
  private var haptics = FakeHaptics()
  private var sounds = FakeSoundEffects()
  private val library = FakeVideoLibrary()
  private val shelf = FakeTapeRepository()
  private val exports = FakeExportSession()
  private var appInfo = FakeAppInfo()
  private val backStack = NavBackStack<NavKey>(ShelfRoute)
  private val navigator = DefaultAppNavigator(backStack)
  private val permission = FakePermission()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private fun TestScope.model(repository: SettingsRepository = this@SettingsModelTest.repository): SettingsModel =
    SettingsModel(repository, haptics, sounds, library, shelf, exports, appInfo).also { runCurrent() }

  @Test
  fun state_whenOpened_showsTheStoredSettings() =
    test {
      assertEquals(Stored, model().state.value.settings)
    }

  @Test
  fun storedSettings_changedElsewhere_areShown() =
    test {
      val model = model()

      repository.update { it.copy(tvGlass = false) }
      runCurrent()

      assertEquals(Stored.copy(tvGlass = false), model.state.value.settings)
    }

  @Test
  fun setAutoPlay_on_isStoredAndShown() =
    test {
      val model = model()

      model.setAutoPlay(true)
      runCurrent()

      assertEquals(Stored.copy(autoPlay = true), repository.settings.value)
      assertEquals(repository.settings.value, model.state.value.settings)
    }

  @Test
  fun setAutoRewind_off_isStored() =
    test {
      val model = model()

      model.setAutoRewind(false)
      runCurrent()

      assertEquals(Stored.copy(autoRewind = false), repository.settings.value)
    }

  @Test
  fun setTapeSpeed_toEp_isStored() =
    test {
      val model = model()

      model.setTapeSpeed(TapeSpeed.EP)
      runCurrent()

      assertEquals(Stored.copy(tapeSpeed = TapeSpeed.EP), repository.settings.value)
    }

  @Test
  fun setTvGlass_off_isStored() =
    test {
      val model = model()

      model.setTvGlass(false)
      runCurrent()

      assertEquals(Stored.copy(tvGlass = false), repository.settings.value)
    }

  @Test
  fun setDeckSounds_off_storesIt() =
    test {
      val model = model()

      model.setDeckSounds(false)
      runCurrent()

      assertEquals(Stored.copy(deckSounds = false), repository.settings.value)
    }

  @Test
  fun state_storedDeckSoundsOff_showsOff() =
    test {
      repository.update { it.copy(deckSounds = false) }

      val model = model()

      assertFalse(model.state.value.settings.deckSounds)
    }

  @Test
  fun setVibration_off_isStored() =
    test {
      val model = model()

      model.setVibration(false)
      runCurrent()

      assertEquals(Stored.copy(vibration = false), repository.settings.value)
    }

  @Test
  fun state_onADeviceThatCanVibrate_offersVibration() =
    test {
      assertTrue(model().state.value.vibrationAvailable)
    }

  @Test
  fun state_onADeviceThatCannotVibrate_doesNotOfferVibration() =
    test {
      haptics = FakeHaptics(available = false)

      assertFalse(model().state.value.vibrationAvailable)
    }

  @Test
  fun state_soundAvailable_showsTheDeckSoundsRow() =
    test {
      assertTrue(model().state.value.soundAvailable)
    }

  @Test
  fun state_soundUnavailable_hidesTheDeckSoundsRow() =
    test {
      sounds = FakeSoundEffects(available = false)

      assertFalse(model().state.value.soundAvailable)
    }

  @Test
  fun setWear_isShownAtOnceAndThenStored() =
    test {
      val model = model()

      model.setWear(0.8f)

      assertEquals(0.8f, model.state.value.settings.wear)
      runCurrent()
      assertEquals(Stored.copy(wear = 0.8f), repository.settings.value)
    }

  @Test
  fun setWear_pastTheEnds_isHeldWithinThem() =
    test {
      val model = model()

      model.setWear(1.5f)
      runCurrent()

      assertEquals(1f, repository.settings.value.wear)
    }

  @Test
  fun setWear_whileAWriteIsUnderWay_storesOnlyTheLastValue() =
    test {
      val slow = GatedSettingsRepository(Stored)
      val model = model(slow)

      model.setWear(0.4f)
      runCurrent()
      model.setWear(0.5f)
      model.setWear(0.6f)
      slow.letOneWriteThrough()
      runCurrent()

      assertEquals(0.6f, model.state.value.settings.wear)

      slow.letOneWriteThrough()
      runCurrent()

      assertEquals(listOf(0.4f, 0.6f), slow.writtenWear)
      assertEquals(0.6f, model.state.value.settings.wear)
    }

  @Test
  fun setWear_thenAnotherSettingChanges_keepsTheWearShown() =
    test {
      val slow = GatedSettingsRepository(Stored)
      val model = model(slow)

      model.setWear(0.4f)
      model.setTvGlass(false)
      runCurrent()
      slow.letOneWriteThrough()
      runCurrent()
      model.setWear(0.9f)
      slow.letOneWriteThrough()
      runCurrent()

      assertEquals(0.9f, model.state.value.settings.wear)
    }

  private suspend fun TestScope.shelved() = shelf.add(VideoRef.Kept("kept"), 7.minutes)

  private fun running() = ExportState.Running(TapeId("tape-0"), fraction = 0.3f, remaining = null)

  @Test
  fun state_accessLimited_showsChooseVideos() =
    test {
      library.access = LibraryAccess.Limited

      assertTrue(model().state.value.chooseVideosShown)
    }

  @Test
  fun state_accessFull_hidesChooseVideos() =
    test {
      assertFalse(model().state.value.chooseVideosShown)
    }

  @Test
  fun resume_accessBecomesLimited_showsChooseVideos() =
    test {
      val model = model()

      library.access = LibraryAccess.Limited
      model.refreshAccess()

      assertTrue(model.state.value.chooseVideosShown)
    }

  @Test
  fun chooseVideos_tapped_asksTheSystemToChooseMore() =
    test {
      SettingsAction.ChooseVideos.perform(model(), navigator, permission)

      assertEquals(1, permission.chooseMores)
    }

  @Test
  fun clearShelf_confirmed_clearsRepository() =
    test {
      shelved()
      val model = model()

      SettingsAction.AskToClearShelf.perform(model, navigator, permission)
      assertTrue(model.state.value.confirmingClear)
      SettingsAction.ConfirmClearShelf.perform(model, navigator, permission)
      runCurrent()

      assertTrue(shelf.current.isEmpty())
      assertFalse(model.state.value.confirmingClear)
    }

  @Test
  fun clearShelf_screenClosedRightAfterConfirm_stillClears() =
    test {
      shelved()
      val model = model()

      model.askToClearShelf()
      model.clearShelf()
      model.viewModelScope.cancel()
      runCurrent()

      assertTrue(shelf.current.isEmpty())
    }

  @Test
  fun clearShelf_exportStartedWhileDialogOpen_doesNotClear() =
    test {
      shelved()
      val model = model()

      model.askToClearShelf()
      exports.current.value = running()
      runCurrent()
      model.clearShelf()
      runCurrent()

      assertEquals(1, shelf.current.size)
      assertFalse(model.state.value.confirmingClear)
    }

  @Test
  fun clearShelf_dismissed_keepsTapes() =
    test {
      shelved()
      val model = model()

      model.askToClearShelf()
      model.keepShelf()
      runCurrent()

      assertEquals(1, shelf.current.size)
      assertFalse(model.state.value.confirmingClear)
    }

  @Test
  fun state_shelfEmpty_hidesClearShelf() =
    test {
      assertFalse(model().state.value.shelfHasTapes)
    }

  @Test
  fun state_shelfWithATape_showsClearShelf() =
    test {
      shelved()

      assertTrue(model().state.value.shelfHasTapes)
    }

  @Test
  fun state_exportRunning_disablesClearShelf() =
    test {
      shelved()
      exports.current.value = running()

      assertTrue(model().state.value.exportRunning)
    }

  @Test
  fun clearShelf_whileExportRunning_doesNotOpenTheDialog() =
    test {
      shelved()
      exports.current.value = running()
      val model = model()

      model.askToClearShelf()

      assertFalse(model.state.value.confirmingClear)
    }

  @Test
  fun state_versionUnknown_hidesVersionRow() =
    test {
      assertNull(model().state.value.version)
    }

  @Test
  fun state_versionKnown_showsIt() =
    test {
      appInfo = FakeAppInfo(AppVersion("1.2.3"))

      assertEquals(AppVersion("1.2.3"), model().state.value.version)
    }

  @Test
  fun showIntro_tapped_opensIntroAndKeepsIntroSeen() =
    test {
      repository.update { it.copy(introSeen = true) }
      val model = model()

      SettingsAction.ShowIntro.perform(model, navigator, permission)
      runCurrent()

      assertEquals(listOf(ShelfRoute, IntroRoute), backStack.toList())
      assertTrue(repository.settings.value.introSeen)
    }

  @Test
  fun licences_tapped_opensLicences() =
    test {
      SettingsAction.ShowLicences.perform(model(), navigator, permission)

      assertEquals(listOf(ShelfRoute, LicencesRoute), backStack.toList())
    }
}

/** Holds each write until it is let through, as a store on a slow disk would. */
private class GatedSettingsRepository(
  initial: AppSettings,
) : SettingsRepository {
  private val gate = Channel<Unit>(Channel.UNLIMITED)
  val writtenWear = mutableListOf<Float>()

  override val settings = MutableStateFlow(initial)

  override suspend fun stored(): AppSettings = settings.value

  override suspend fun update(block: (AppSettings) -> AppSettings) {
    gate.receive()
    val before = settings.value
    settings.update(block)
    if (settings.value.wear != before.wear) writtenWear += settings.value.wear
  }

  fun letOneWriteThrough() {
    gate.trySend(Unit)
  }
}

private class FakePermission : VideoLibraryPermission {
  var chooseMores = 0

  override fun request() = Unit

  override fun chooseMore() {
    chooseMores++
  }

  override fun openSettings() = Unit
}

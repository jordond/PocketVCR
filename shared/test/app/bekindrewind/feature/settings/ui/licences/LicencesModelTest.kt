package app.bekindrewind.feature.settings.ui.licences

import app.bekindrewind.core.domain.licences.FakeLicenceRepository
import app.bekindrewind.core.domain.licences.Licence
import app.bekindrewind.core.domain.licences.LicenceId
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val Apple = Licence(LicenceId("apple"), "Apple", "MIT License")
private val Pear = Licence(LicenceId("pear"), "Pear", "MIT License")

@OptIn(ExperimentalCoroutinesApi::class)
class LicencesModelTest {
  private val dispatcher = StandardTestDispatcher()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private fun TestScope.model(texts: Map<LicenceId, String> = emptyMap()): LicencesModel {
    val model = LicencesModel(FakeLicenceRepository(listOf(Apple, Pear), texts))
    runCurrent()
    return model
  }

  @Test
  fun open_licenceTapped_showsItsText() =
    test {
      val model = model(mapOf(Apple.id to "First paragraph\nstill first\n\nSecond paragraph"))

      model.open(Apple.id)
      runCurrent()

      assertEquals(
        LicencesModel.OpenLicence.Text(
          "Apple",
          "MIT License",
          listOf("First paragraph\nstill first", "Second paragraph"),
        ),
        model.state.value.open,
      )
    }

  @Test
  fun open_textUnreadable_showsTheNotice() =
    test {
      val model = model()

      model.open(Pear.id)
      runCurrent()

      assertEquals(LicencesModel.OpenLicence.Unreadable("Pear", "MIT License"), model.state.value.open)
    }

  @Test
  fun closeText_textOpen_showsTheList() =
    test {
      val model = model(mapOf(Apple.id to "Text"))
      model.open(Apple.id)
      runCurrent()

      model.closeText()
      runCurrent()

      assertNull(model.state.value.open)
    }
}

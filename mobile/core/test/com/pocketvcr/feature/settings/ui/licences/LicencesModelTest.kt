package com.pocketvcr.feature.settings.ui.licences

import com.pocketvcr.core.data.licences.FakeLicenceRepository
import com.pocketvcr.core.model.licences.Licence
import com.pocketvcr.core.model.licences.LicenceId
import com.pocketvcr.testing.ModelTest
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val Apple = Licence(LicenceId("apple"), "Apple", "MIT License")
private val Pear = Licence(LicenceId("pear"), "Pear", "MIT License")

class LicencesModelTest : ModelTest() {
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

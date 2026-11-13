package app.bekindrewind.feature.settings.ui.licences

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.licences.Licence
import app.bekindrewind.core.domain.licences.LicenceId
import app.bekindrewind.core.domain.licences.LicenceRepository
import dev.stateholder.extensions.viewmodel.StateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.launch

/** Lists the licences and shows the text of one at a time, inside the same screen. */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class LicencesModel(
  private val repository: LicenceRepository,
) : StateViewModel<LicencesModel.State>(State()) {
  init {
    viewModelScope.launch {
      val licences = repository.list()
      updateState { it.copy(loading = false, licences = licences) }
    }
  }

  fun open(id: LicenceId) {
    val licence = state.value.licences.firstOrNull { it.id == id } ?: return
    viewModelScope.launch {
      val text = repository.text(id)
      val open =
        text?.let { OpenLicence.Text(licence.name, licence.licenceName, licenceParagraphs(it)) }
          ?: OpenLicence.Unreadable(licence.name, licence.licenceName)
      updateState { it.copy(open = open) }
    }
  }

  fun closeText() = updateState { it.copy(open = null) }

  @Immutable
  internal data class State(
    val loading: Boolean = true,
    val licences: List<Licence> = emptyList(),
    val open: OpenLicence? = null,
  )

  @Immutable
  internal sealed interface OpenLicence {
    val name: String
    val licenceName: String

    data class Text(
      override val name: String,
      override val licenceName: String,
      val paragraphs: List<String>,
    ) : OpenLicence

    data class Unreadable(
      override val name: String,
      override val licenceName: String,
    ) : OpenLicence
  }
}

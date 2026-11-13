package app.bekindrewind.feature.intro.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.settings.SettingsRepository
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class IntroModel(
  private val repository: SettingsRepository,
) : ViewModel() {
  fun markSeen() {
    // The screen is closed straight after, which clears this scope; ATOMIC lets the write start even then.
    viewModelScope.launch(start = CoroutineStart.ATOMIC) {
      withContext(NonCancellable) { repository.update { it.copy(introSeen = true) } }
    }
  }
}

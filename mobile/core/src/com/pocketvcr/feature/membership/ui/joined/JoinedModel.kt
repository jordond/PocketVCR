package com.pocketvcr.feature.membership.ui.joined

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.membership.Standing
import dev.stateholder.extensions.viewmodel.StateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey

@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class JoinedModel(
  repository: MembershipRepository,
) : StateViewModel<JoinedModel.State>(State(repository.standing.value)) {
  init {
    repository.standing.mergeState { state, standing -> state.copy(standing = standing) }
  }

  @Immutable
  internal data class State(
    val standing: Standing,
  )
}

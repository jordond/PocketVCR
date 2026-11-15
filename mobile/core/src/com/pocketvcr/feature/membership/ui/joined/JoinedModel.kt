package com.pocketvcr.feature.membership.ui.joined

import androidx.lifecycle.ViewModel
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.StateFlow

/** The takeover only shows the card, so it holds nothing but the standing the card's date comes from. */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class JoinedModel(
  repository: MembershipRepository,
) : ViewModel() {
  val standing: StateFlow<Standing> = repository.standing
}

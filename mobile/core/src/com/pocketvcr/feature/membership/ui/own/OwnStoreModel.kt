package com.pocketvcr.feature.membership.ui.own

import androidx.lifecycle.ViewModel
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.SeeStore
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.feature.membership.domain.BuyFlow
import com.pocketvcr.feature.membership.ui.SaleModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey

/** Own the Store's page (screens.md section 10h). */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class OwnStoreModel(
  repository: MembershipRepository,
  buyFlow: BuyFlow,
  seeStore: SeeStore,
) : SaleModel(repository, buyFlow, seeStore, StoreItem.OwnTheStore) {
  val stocked: Set<Pack> = repository.stocked
}

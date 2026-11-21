package com.pocketvcr.feature.membership.ui.category

import androidx.lifecycle.ViewModel
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.SeeStore
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.feature.membership.domain.BuyFlow
import com.pocketvcr.feature.membership.ui.SaleModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey

/** A kind's bundle, every pack of it now and later, sold at the foot of its category. */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class BundleModel(
  repository: MembershipRepository,
  buyFlow: BuyFlow,
  seeStore: SeeStore,
) : SaleModel(repository, buyFlow, seeStore, item = null) {
  /** Only the first call has an effect. */
  fun open(kind: PackKind) {
    if (state.value.item == null) sell(StoreItem.Bundle(kind))
  }
}

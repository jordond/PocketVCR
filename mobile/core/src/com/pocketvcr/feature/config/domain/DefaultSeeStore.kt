package com.pocketvcr.feature.config.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.ReadDisplay
import com.pocketvcr.core.domain.config.SeeStore
import com.pocketvcr.core.domain.config.StoreDisplayRepository
import com.pocketvcr.core.domain.config.onShelfButton
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultSeeStore(
  private val readDisplay: ReadDisplay,
  private val storeDisplay: StoreDisplayRepository,
) : SeeStore {
  override suspend fun invoke() {
    val reading = readDisplay().filterNotNull().first()
    reading.store
      .onShelfButton(reading.facts)
      ?.takeIf { it !in reading.seen }
      ?.let { storeDisplay.see(listOf(it)) }
  }
}

package com.pocketvcr.feature.deck

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.deck.DeckSettings
import com.pocketvcr.core.domain.settings.SettingsRepository
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

@BindingContainer
@ContributesTo(AppScope::class)
internal object DeckModule {
  /** Read each time it is needed, so a changed setting takes effect without a restart. */
  @Provides
  fun provideDeckSettings(settings: SettingsRepository): DeckSettings = settings.settings.value.deck
}

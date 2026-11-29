package com.pocketvcr.core.domain.deck

import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.deck.DeckSettings
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

@BindingContainer
@ContributesTo(AppScope::class)
internal object DeckBindings {
  /**
   * Read each time it is needed, so a changed setting takes effect without a restart.
   */
  @Provides
  fun provideDeckSettings(settings: SettingsRepository): DeckSettings = settings.settings.value.deck
}

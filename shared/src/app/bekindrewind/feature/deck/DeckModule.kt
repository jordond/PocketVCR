package app.bekindrewind.feature.deck

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.deck.DeckSettings
import app.bekindrewind.core.domain.settings.SettingsRepository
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

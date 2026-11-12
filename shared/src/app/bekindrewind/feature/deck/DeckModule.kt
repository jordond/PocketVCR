package app.bekindrewind.feature.deck

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.deck.DeckSettings
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

@BindingContainer
@ContributesTo(AppScope::class)
internal object DeckModule {
  /** Read each time it is needed, so a stored setting can replace the default without a restart. */
  @Provides
  fun provideDeckSettings(): DeckSettings = DeckSettings()
}

package app.bekindrewind.core.platform.sound

import app.bekindrewind.core.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@BindingContainer
@ContributesTo(AppScope::class)
internal object SoundModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideAudioOutput(): AudioOutput = KodioAudioOutput()

  @Provides
  fun provideSoundSamples(): SoundSamples = ResourceSoundSamples

  @Provides
  @SingleIn(AppScope::class)
  fun provideSoundEffects(default: () -> DefaultSoundEffects): SoundEffects =
    if (audioPlatformPlays) default() else NoSoundEffects
}

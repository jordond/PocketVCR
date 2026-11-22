package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.ExperimentAttributes
import com.pocketvcr.core.domain.config.ExperimentKey
import com.pocketvcr.core.domain.config.ExperimentVariant
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/** RevenueCat's subscriber attributes on android and ios, [NoExperimentAttributes] on desktop and web. */
internal expect fun platformExperimentAttributes(billing: Billing): ExperimentAttributes

@BindingContainer
@ContributesTo(AppScope::class)
internal object ExperimentAttributesModule {
  // It takes [Billing] so that billing is made, and so configured, before an attribute is set.
  @Provides
  @SingleIn(AppScope::class)
  fun provideExperimentAttributes(billing: Billing): ExperimentAttributes = platformExperimentAttributes(billing)
}

/** Where nothing is sold: nothing to set. */
internal object NoExperimentAttributes : ExperimentAttributes {
  override val ready: Boolean = false

  override fun set(arms: Map<ExperimentKey, ExperimentVariant>) = Unit
}

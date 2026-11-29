package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.config.ExperimentKey
import com.pocketvcr.core.model.config.ExperimentVariant
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

internal expect fun platformExperimentAttributes(billing: Billing): ExperimentAttributes

@BindingContainer
@ContributesTo(AppScope::class)
internal object ExperimentAttributesBindings {
  /**
   * Takes [Billing] so billing is made, and so configured, before an attribute is set.
   */
  @Provides
  @SingleIn(AppScope::class)
  fun provideExperimentAttributes(billing: Billing): ExperimentAttributes = platformExperimentAttributes(billing)
}

internal object NoExperimentAttributes : ExperimentAttributes {
  override val ready: Boolean = false

  override fun set(arms: Map<ExperimentKey, ExperimentVariant>) = Unit
}

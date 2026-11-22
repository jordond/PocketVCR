package com.pocketvcr.core.domain.config

/** Records each set of arms, as RevenueCat would be told them, by attribute. */
class FakeExperimentAttributes(
  override var ready: Boolean = true,
) : ExperimentAttributes {
  val sets = mutableListOf<Map<String, String>>()

  override fun set(arms: Map<ExperimentKey, ExperimentVariant>) {
    sets += arms.entries.associate { (key, variant) -> key.attribute to variant.value }
  }
}

package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.model.config.ExperimentKey
import com.pocketvcr.core.model.config.ExperimentVariant

internal class FakeExperimentAttributes(
  override var ready: Boolean = true,
) : ExperimentAttributes {
  val sets = mutableListOf<Map<String, String>>()

  override fun set(arms: Map<ExperimentKey, ExperimentVariant>) {
    sets += arms.entries.associate { (key, variant) -> key.attribute to variant.value }
  }
}

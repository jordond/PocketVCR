package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.model.config.ExperimentKey
import com.pocketvcr.core.model.config.ExperimentVariant

/**
 * Reports the experiment arms the customer is in, so purchases can be told apart by arm: RevenueCat's
 * subscriber attributes on the phones, nothing on desktop and web. It only sets, so a customer who
 * leaves an experiment, by buying say, keeps the arm it bought in.
 */
internal interface ExperimentAttributes {
  /**
   * False where nothing is sold or billing is not configured, and then nothing is set.
   */
  val ready: Boolean

  fun set(arms: Map<ExperimentKey, ExperimentVariant>)
}

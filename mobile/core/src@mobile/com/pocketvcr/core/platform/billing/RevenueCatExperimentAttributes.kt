package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.model.config.ExperimentKey
import com.pocketvcr.core.model.config.ExperimentVariant
import com.revenuecat.purchases.kmp.Purchases

/**
 * Sets `exp_<key>` = variant on the customer [RevenueCatBilling] configured. Ready only once [billing] has
 * configured the SDK with a key, so a build with no key sets nothing.
 */
internal class RevenueCatExperimentAttributes(
  private val billing: Billing,
) : ExperimentAttributes {
  override val ready: Boolean get() = billing.available && Purchases.isConfigured

  override fun set(arms: Map<ExperimentKey, ExperimentVariant>) {
    if (ready) {
      Purchases.sharedInstance.setAttributes(
        arms.entries.associate { (key, variant) ->
          key.attribute to
            variant.value
        },
      )
    }
  }
}

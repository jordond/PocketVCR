package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.domain.config.ExperimentAttributes
import com.pocketvcr.core.domain.config.ExperimentKey
import com.pocketvcr.core.domain.config.ExperimentVariant
import com.revenuecat.purchases.kmp.Purchases

/**
 * The arms reported as RevenueCat subscriber attributes, `exp_<key>` = variant, on the customer
 * [RevenueCatBilling] configured. Ready only once the SDK is configured, which [billing] does when it
 * is made with a key; a build with no key sells nothing and sets nothing.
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

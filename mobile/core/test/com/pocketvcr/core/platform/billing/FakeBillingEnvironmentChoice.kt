package com.pocketvcr.core.platform.billing

import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeBillingEnvironmentChoice(
  override val available: Boolean = true,
) : BillingEnvironmentChoice {
  override val environment = MutableStateFlow(BillingEnvironment.Test)

  override suspend fun choose(environment: BillingEnvironment) {
    if (available) this.environment.value = environment
  }
}

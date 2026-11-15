package com.pocketvcr.core.domain.membership

import kotlinx.coroutines.flow.MutableStateFlow

class FakeStandingOverride(
  override val available: Boolean = true,
) : StandingOverride {
  override val standing = MutableStateFlow<Standing?>(null)

  override fun set(standing: Standing?) {
    if (available) this.standing.value = standing
  }
}

package com.pocketvcr.core.data.membership

import com.pocketvcr.core.model.membership.Standing
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeStandingOverride(
  override val available: Boolean = true,
) : StandingOverride {
  override val standing = MutableStateFlow<Standing?>(null)

  override fun set(standing: Standing?) {
    if (available) this.standing.value = standing
  }
}

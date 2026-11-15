package com.pocketvcr.core.domain.membership

import kotlinx.coroutines.flow.StateFlow

/**
 * A development build's switch for being a member or a guest without a store, which is also how
 * desktop is used past the gates. It does nothing in a release build.
 */
interface StandingOverride {
  val available: Boolean

  /** The standing to use in place of the stored one, or null to use the stored one. */
  val standing: StateFlow<Standing?>

  fun set(standing: Standing?)
}

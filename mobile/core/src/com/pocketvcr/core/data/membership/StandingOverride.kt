package com.pocketvcr.core.data.membership

import com.pocketvcr.core.model.membership.Standing
import kotlinx.coroutines.flow.StateFlow

/**
 * Lets a development build set what is owned without a store, which is also how desktop gets past the
 * gates. A non-null [standing] is used in place of the stored one. Does nothing in a release build.
 */
internal interface StandingOverride {
  val available: Boolean

  val standing: StateFlow<Standing?>

  fun set(standing: Standing?)
}

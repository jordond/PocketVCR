package com.pocketvcr.feature.player.ui

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

internal enum class TapeIdent {
  None,

  Logo,

  Cut,
}

/**
 * The logo plays this long before the cut, and the cut this long over the footage, as on the site (`ident.ts`).
 */
internal val IdentLength: Duration = 2600.milliseconds
internal val CutLength: Duration = 220.milliseconds

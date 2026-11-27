package com.pocketvcr.feature.deck.ui

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** The rewind logo at the head of a tape, on the television. */
internal enum class TapeIdent {
  None,

  /** The logo plays while the tape holds at its start. */
  Logo,

  /** The tape plays, and the logo cuts into it. */
  Cut,
}

/** The logo plays this long before the cut, and the cut this long over the footage, as on the site (`ident.ts`). */
internal val IdentLength: Duration = 2600.milliseconds
internal val CutLength: Duration = 220.milliseconds

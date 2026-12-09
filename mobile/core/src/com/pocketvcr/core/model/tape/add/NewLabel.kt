package com.pocketvcr.core.model.tape.add

import com.pocketvcr.core.model.tape.sleeve.Sleeve

/**
 * Names a new tape and picks its [sleeve] as it is made. A blank [name] leaves the tape dated.
 */
internal data class NewLabel(
  val name: String?,
  val sleeve: Sleeve,
)

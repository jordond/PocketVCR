package com.pocketvcr.core.model.tape.sleeve

import com.pocketvcr.core.model.tape.TapeId

internal enum class Sleeve {
  Magenta,
  Teal,
  Yellow,
  InkSoft,
  Orange,
  Lime,
  ;

  companion object {
    /**
     * Takes [count], the tapes already on the shelf, so neighbours differ.
     */
    fun next(count: Int): Sleeve = entries[count.mod(entries.size)]

    /**
     * Gives a tape stored without a sleeve the same one every time.
     */
    fun stableFor(id: TapeId): Sleeve = entries[id.value.hashCode().mod(entries.size)]
  }
}

package com.pocketvcr.core.domain.tape

enum class Sleeve {
  Magenta,
  Teal,
  Yellow,
  InkSoft,
  Orange,
  Lime,
  ;

  companion object {
    /** The sleeve a tape gets when [count] tapes are already on the shelf, so neighbours differ. */
    fun next(count: Int): Sleeve = entries[count.mod(entries.size)]

    /** The same sleeve for the same [id], for a tape that was stored without one. */
    fun stableFor(id: TapeId): Sleeve = entries[id.value.hashCode().mod(entries.size)]
  }
}

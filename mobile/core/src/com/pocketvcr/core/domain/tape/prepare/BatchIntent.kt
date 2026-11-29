package com.pocketvcr.core.domain.tape.prepare

internal enum class BatchIntent {
  /**
   * A live add: its new parts may come off, and a tape it made may go, when one fails or the add is undone.
   */
  Add,

  /**
   * Work the queue found: nothing is ever taken off.
   */
  Adopt,

  /**
   * One video's copy, made for a `copyFor` asker that waits on it by name.
   */
  Copy,
}

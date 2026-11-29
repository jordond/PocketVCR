package com.pocketvcr.core.model.tape.shelf

/**
 * Tells, when the shelf is next in front, of something that ended while the user was elsewhere or on a screen
 * that closed with it.
 */
internal enum class ShelfNotice {
  // No tape was shelved, since none of the videos it was being made of could be made ready.
  NoneCouldBePlayed,

  // A picked video could not be made ready after its tape was shelved, so the tape came off.
  VideoCouldNotBePlayed,
}

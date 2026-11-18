package com.pocketvcr.core.domain.tape

import kotlinx.coroutines.flow.Flow

/** Something that ended while the user was elsewhere, or on a screen that closed with it, which the shelf says when it is next in front. */
enum class ShelfNotice {
  /** No tape was shelved, since none of the videos it was being made of could be made ready. */
  NoneCouldBePlayed,

  /** A picked video could not be made ready after its tape was shelved, so the tape came off. */
  VideoCouldNotBePlayed,
}

interface ShelfNotices {
  /** Each notice once, kept until it is collected. */
  val notices: Flow<ShelfNotice>

  fun post(notice: ShelfNotice)
}

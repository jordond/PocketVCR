package com.pocketvcr.core.data.tape

import com.pocketvcr.core.model.tape.shelf.ShelfNotice
import kotlinx.coroutines.flow.Flow

internal interface ShelfNotices {
  /**
   * Gives each notice once, and keeps it until it is collected.
   */
  val notices: Flow<ShelfNotice>

  fun post(notice: ShelfNotice)
}

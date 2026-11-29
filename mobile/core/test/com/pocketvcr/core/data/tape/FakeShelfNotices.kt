package com.pocketvcr.core.data.tape

import com.pocketvcr.core.model.tape.shelf.ShelfNotice
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

internal class FakeShelfNotices : ShelfNotices {
  private val held = Channel<ShelfNotice>(Channel.UNLIMITED)
  val posted = mutableListOf<ShelfNotice>()

  override val notices: Flow<ShelfNotice> = held.receiveAsFlow()

  override fun post(notice: ShelfNotice) {
    posted += notice
    held.trySend(notice)
  }
}

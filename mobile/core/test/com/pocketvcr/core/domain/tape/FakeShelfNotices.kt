package com.pocketvcr.core.domain.tape

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

class FakeShelfNotices : ShelfNotices {
  private val held = Channel<ShelfNotice>(Channel.UNLIMITED)
  val posted = mutableListOf<ShelfNotice>()

  override val notices: Flow<ShelfNotice> = held.receiveAsFlow()

  override fun post(notice: ShelfNotice) {
    posted += notice
    held.trySend(notice)
  }
}

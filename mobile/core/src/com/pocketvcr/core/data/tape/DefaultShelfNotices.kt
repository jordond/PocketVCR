package com.pocketvcr.core.data.tape

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.tape.shelf.ShelfNotice
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Holds notices in memory for the life of the app: a notice of work that died with the process has
 * nothing left to speak of.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultShelfNotices : ShelfNotices {
  private val held = Channel<ShelfNotice>(Channel.UNLIMITED)

  override val notices: Flow<ShelfNotice> = held.receiveAsFlow()

  override fun post(notice: ShelfNotice) {
    held.trySend(notice)
  }
}

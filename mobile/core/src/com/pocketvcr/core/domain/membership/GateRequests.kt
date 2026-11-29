package com.pocketvcr.core.domain.membership

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.membership.Gate
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Lets a Model open the members-only sheet for a gate. The sheet's host collects, so no screen owns the sheet. Each
 * request reaches one collector once, and one made before the host collects waits for it.
 */
@Inject
@SingleIn(AppScope::class)
internal class GateRequests {
  private val pending = Channel<Gate>(Channel.UNLIMITED)

  val requests: Flow<Gate> = pending.receiveAsFlow()

  fun request(gate: Gate) {
    pending.trySend(gate)
  }
}

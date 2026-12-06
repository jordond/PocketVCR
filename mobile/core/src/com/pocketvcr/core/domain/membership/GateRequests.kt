package com.pocketvcr.core.domain.membership

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.membership.Gate
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Names a second way out of a gate's sheet, beside buying the card, for a screen that can go on without it.
 */
internal enum class GateAside {
  // Keeps the label but puts the tape back in its sleeve.
  SaveInSleeve,
}

/**
 * Says how a gate's sheet closed, to the screen that asked.
 */
internal enum class GateAnswer {
  // The card arrived, so what was locked is open.
  Joined,
  Aside,
  Closed,
}

/**
 * Carries one gate to the sheet's host. [answer] is completed once, when the sheet closes or another gate takes its
 * place.
 */
internal class GateRequest(
  val gate: Gate,
  val aside: GateAside? = null,
) {
  private val answered = CompletableDeferred<GateAnswer>()

  fun answer(answer: GateAnswer) {
    answered.complete(answer)
  }

  suspend fun await(): GateAnswer = answered.await()
}

/**
 * Lets a Model open the members-only sheet for a gate. The sheet's host collects, so no screen owns the sheet. Each
 * request reaches one collector once, and one made before the host collects waits for it.
 */
@Inject
@SingleIn(AppScope::class)
internal class GateRequests {
  private val pending = Channel<GateRequest>(Channel.UNLIMITED)

  val requests: Flow<GateRequest> = pending.receiveAsFlow()

  fun request(gate: Gate) {
    pending.trySend(GateRequest(gate))
  }

  /**
   * Opens the sheet with [aside] as its second way out, and suspends until it closes.
   */
  suspend fun ask(
    gate: Gate,
    aside: GateAside,
  ): GateAnswer {
    val request = GateRequest(gate, aside)
    pending.trySend(request)
    return request.await()
  }
}

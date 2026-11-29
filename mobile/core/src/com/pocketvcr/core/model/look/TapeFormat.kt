package com.pocketvcr.core.model.look

import com.pocketvcr.core.model.store.Pack
import kotlinx.serialization.Serializable

/**
 * A name is stored with a tape's look: never change one.
 */
@Serializable
internal enum class TapeFormat(
  val pack: Pack,
) {
  Vhs(Pack.Vhs),
  Betamax(Pack.Betamax),
  Hi8(Pack.Hi8),
  Cctv(Pack.Cctv),
  Broadcast(Pack.Broadcast),
}

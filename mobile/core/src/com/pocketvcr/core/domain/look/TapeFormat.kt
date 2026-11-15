package com.pocketvcr.core.domain.look

import com.pocketvcr.core.domain.store.Pack
import kotlinx.serialization.Serializable

/**
 * The kind of tape a look is of: its picture and its own on-screen text. The names are stored
 * with a tape's look, so they are permanent.
 */
@Serializable
enum class TapeFormat(
  /** The pack the format comes in. */
  val pack: Pack,
) {
  Vhs(Pack.Vhs),
  Betamax(Pack.Betamax),
  Hi8(Pack.Hi8),
  Cctv(Pack.Cctv),
  Broadcast(Pack.Broadcast),
}

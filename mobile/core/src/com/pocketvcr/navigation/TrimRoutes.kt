package com.pocketvcr.navigation

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Duration

@Serializable
@SerialName("com.pocketvcr.feature.trim.navigation.TrimRoute")
internal data class TrimRoute(
  val tape: TapeId,
  val part: PartId,
  // Null opens the picture at the start.
  val at: Duration? = null,
  val from: TrimOrigin = TrimOrigin.Shelf,
) : Route

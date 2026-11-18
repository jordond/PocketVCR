package com.pocketvcr.feature.trim.navigation

import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.ui.navigation.TrimOrigin
import kotlinx.serialization.Serializable
import kotlin.time.Duration

@Serializable
internal data class TrimRoute(
  val tape: TapeId,
  val part: PartId,
  val at: Duration? = null,
  val from: TrimOrigin = TrimOrigin.Shelf,
) : NavKey

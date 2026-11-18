package com.pocketvcr.feature.library.navigation

import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.domain.tape.TapeId
import kotlinx.serialization.Serializable

@Serializable
internal data object ShelfRoute : NavKey

@Serializable
internal data class LabelMakerRoute(
  val tape: TapeId,
) : NavKey

@Serializable
internal data class VideoGridRoute(
  val addTo: TapeId? = null,
) : NavKey

@Serializable
internal data class TapeContentsRoute(
  val tape: TapeId,
) : NavKey

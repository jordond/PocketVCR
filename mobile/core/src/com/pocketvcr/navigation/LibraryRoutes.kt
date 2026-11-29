package com.pocketvcr.navigation

import com.pocketvcr.core.model.tape.TapeId
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("com.pocketvcr.feature.library.navigation.ShelfRoute")
internal data object ShelfRoute : Route

@Serializable
@SerialName("com.pocketvcr.feature.library.navigation.LabelMakerRoute")
internal data class LabelMakerRoute(
  val tape: TapeId,
) : Route

@Serializable
@SerialName("com.pocketvcr.feature.library.navigation.VideoGridRoute")
internal data class VideoGridRoute(
  val addTo: TapeId? = null,
) : Route

@Serializable
@SerialName("com.pocketvcr.feature.library.navigation.TapeContentsRoute")
internal data class TapeContentsRoute(
  val tape: TapeId,
) : Route

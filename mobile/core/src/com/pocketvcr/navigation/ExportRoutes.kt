package com.pocketvcr.navigation

import com.pocketvcr.core.model.tape.TapeId
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("com.pocketvcr.feature.export.navigation.ExportRoute")
internal data class ExportRoute(
  val tape: TapeId,
) : Route

package com.pocketvcr.navigation

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * With [splash] it opens with the rewind logo in front of the first card, as on the first launch.
 */
@Serializable
@SerialName("com.pocketvcr.feature.intro.navigation.IntroRoute")
internal data class IntroRoute(
  val splash: Boolean = false,
) : Route

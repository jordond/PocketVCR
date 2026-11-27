package com.pocketvcr.feature.intro.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** The intro. With [splash] it opens with the rewind logo in front of the first card, as on the first launch. */
@Serializable
internal data class IntroRoute(
  val splash: Boolean = false,
) : NavKey

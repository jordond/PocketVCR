package com.pocketvcr.feature.counter.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** The web app's start: the counter, where a picked video is taped into the deck and plays. */
@Serializable
internal data object CounterRoute : NavKey

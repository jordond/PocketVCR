package com.pocketvcr.feature.settings.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
internal data object SettingsRoute : NavKey

@Serializable
internal data object LicencesRoute : NavKey

@Serializable
internal data object AppIconRoute : NavKey

@Serializable
internal data object DeckRoute : NavKey

@Serializable
internal data object InternalSettingsRoute : NavKey

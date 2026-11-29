package com.pocketvcr.navigation

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("com.pocketvcr.feature.settings.navigation.SettingsRoute")
internal data object SettingsRoute : Route

@Serializable
@SerialName("com.pocketvcr.feature.settings.navigation.LicencesRoute")
internal data object LicencesRoute : Route

@Serializable
@SerialName("com.pocketvcr.feature.settings.navigation.AppIconRoute")
internal data object AppIconRoute : Route

@Serializable
@SerialName("com.pocketvcr.feature.settings.navigation.DeckRoute")
internal data object DeckStyleRoute : Route

@Serializable
@SerialName("com.pocketvcr.feature.settings.navigation.InternalSettingsRoute")
internal data object InternalSettingsRoute : Route

package com.pocketvcr.ui.navigation

import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.domain.analytics.Screen
import com.pocketvcr.feature.deck.navigation.PlayerRoute
import com.pocketvcr.feature.export.navigation.ExportRoute
import com.pocketvcr.feature.intro.navigation.IntroRoute
import com.pocketvcr.feature.library.navigation.LabelMakerRoute
import com.pocketvcr.feature.library.navigation.ShelfRoute
import com.pocketvcr.feature.library.navigation.TapeContentsRoute
import com.pocketvcr.feature.library.navigation.VideoGridRoute
import com.pocketvcr.feature.membership.navigation.CardRoute
import com.pocketvcr.feature.membership.navigation.CategoryRoute
import com.pocketvcr.feature.membership.navigation.JoinedRoute
import com.pocketvcr.feature.membership.navigation.OwnStoreRoute
import com.pocketvcr.feature.membership.navigation.PackRoute
import com.pocketvcr.feature.membership.navigation.StoreRoute
import com.pocketvcr.feature.settings.navigation.AppIconRoute
import com.pocketvcr.feature.settings.navigation.DeckRoute
import com.pocketvcr.feature.settings.navigation.LicencesRoute
import com.pocketvcr.feature.settings.navigation.SettingsRoute
import com.pocketvcr.feature.trim.navigation.TrimRoute

/**
 * The screen a route is counted as: its kind alone, never which tape, pack or video it shows.
 * Null for a route that is not counted: the internal settings, the kit gallery and the web's counter.
 */
internal fun screenOf(route: NavKey?): Screen? =
  when (route) {
    is IntroRoute -> Screen.Intro
    ShelfRoute -> Screen.Shelf
    is VideoGridRoute -> Screen.VideoGrid
    is LabelMakerRoute -> Screen.LabelMaker
    is TapeContentsRoute -> Screen.TapeContents
    is TrimRoute -> Screen.Trim
    is PlayerRoute -> Screen.Player
    is ExportRoute -> Screen.Export
    StoreRoute -> Screen.Store
    CardRoute -> Screen.Card
    is CategoryRoute -> Screen.Category
    is PackRoute -> Screen.Pack
    OwnStoreRoute -> Screen.OwnStore
    is JoinedRoute -> Screen.Joined
    SettingsRoute -> Screen.Settings
    DeckRoute -> Screen.Deck
    AppIconRoute -> Screen.AppIcon
    LicencesRoute -> Screen.Licences
    else -> null
  }

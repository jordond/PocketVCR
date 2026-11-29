package com.pocketvcr.app

import com.pocketvcr.core.model.analytics.ScreenKind
import com.pocketvcr.navigation.AppIconRoute
import com.pocketvcr.navigation.CardRoute
import com.pocketvcr.navigation.CategoryRoute
import com.pocketvcr.navigation.CounterRoute
import com.pocketvcr.navigation.DeckStyleRoute
import com.pocketvcr.navigation.ExportRoute
import com.pocketvcr.navigation.InternalSettingsRoute
import com.pocketvcr.navigation.IntroRoute
import com.pocketvcr.navigation.JoinedRoute
import com.pocketvcr.navigation.LabelMakerRoute
import com.pocketvcr.navigation.LicencesRoute
import com.pocketvcr.navigation.OwnStoreRoute
import com.pocketvcr.navigation.PackRoute
import com.pocketvcr.navigation.PlayerRoute
import com.pocketvcr.navigation.Route
import com.pocketvcr.navigation.SettingsRoute
import com.pocketvcr.navigation.ShelfRoute
import com.pocketvcr.navigation.StoreRoute
import com.pocketvcr.navigation.TapeContentsRoute
import com.pocketvcr.navigation.TrimRoute
import com.pocketvcr.navigation.VideoGridRoute

/**
 * Counts a route by its kind alone, never which tape, pack or video it shows. Gives null for a route that is
 * not counted: the internal settings and the web's counter.
 */
internal fun screenOf(route: Route?): ScreenKind? =
  when (route) {
    null -> null
    is IntroRoute -> ScreenKind.Intro
    ShelfRoute -> ScreenKind.Shelf
    is VideoGridRoute -> ScreenKind.VideoGrid
    is LabelMakerRoute -> ScreenKind.LabelMaker
    is TapeContentsRoute -> ScreenKind.TapeContents
    is TrimRoute -> ScreenKind.Trim
    is PlayerRoute -> ScreenKind.Player
    is ExportRoute -> ScreenKind.Export
    StoreRoute -> ScreenKind.Store
    CardRoute -> ScreenKind.Card
    is CategoryRoute -> ScreenKind.Category
    is PackRoute -> ScreenKind.Pack
    OwnStoreRoute -> ScreenKind.OwnStore
    is JoinedRoute -> ScreenKind.Joined
    SettingsRoute -> ScreenKind.Settings
    DeckStyleRoute -> ScreenKind.Deck
    AppIconRoute -> ScreenKind.AppIcon
    LicencesRoute -> ScreenKind.Licences
    InternalSettingsRoute, CounterRoute -> null
  }

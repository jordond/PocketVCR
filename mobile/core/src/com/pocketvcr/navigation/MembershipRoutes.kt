package com.pocketvcr.navigation

import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("com.pocketvcr.feature.membership.navigation.StoreRoute")
internal data object StoreRoute : Route

@Serializable
@SerialName("com.pocketvcr.feature.membership.navigation.CardRoute")
internal data object CardRoute : Route

@Serializable
@SerialName("com.pocketvcr.feature.membership.navigation.CategoryRoute")
internal data class CategoryRoute(
  val kind: PackKind,
) : Route

@Serializable
@SerialName("com.pocketvcr.feature.membership.navigation.PackRoute")
internal data class PackRoute(
  val pack: Pack,
) : Route

@Serializable
@SerialName("com.pocketvcr.feature.membership.navigation.OwnStoreRoute")
internal data object OwnStoreRoute : Route

/**
 * Comes off the back stack once it is left.
 */
@Serializable
@SerialName("com.pocketvcr.feature.membership.navigation.JoinedRoute")
internal data class JoinedRoute(
  val item: StoreItem,
) : Route

package com.pocketvcr.feature.membership.navigation

import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem
import kotlinx.serialization.Serializable

@Serializable
internal data object StoreRoute : NavKey

@Serializable
internal data object CardRoute : NavKey

@Serializable
internal data class CategoryRoute(
  val kind: PackKind,
) : NavKey

@Serializable
internal data class PackRoute(
  val pack: Pack,
) : NavKey

@Serializable
internal data object OwnStoreRoute : NavKey

/** The takeover that follows a purchase of [item]. Leaving it takes it off the back stack. */
@Serializable
internal data class JoinedRoute(
  val item: StoreItem,
) : NavKey

package com.pocketvcr.ui.navigation

import kotlinx.serialization.Serializable

/**
 * How a tape reaches the player. A new tape is dropped again when its first load is cancelled or
 * fails before the deck takes it.
 */
@Serializable
enum class PlayerEntry { NewTape, FromShelf }

package app.bekindrewind.ui.navigation

import kotlinx.serialization.Serializable

/** How a tape reaches the player, which decides whether the takeover starts with the conversion. */
@Serializable
enum class PlayerEntry { NewTape, FromShelf }

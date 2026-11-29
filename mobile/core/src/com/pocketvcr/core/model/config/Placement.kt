package com.pocketvcr.core.model.config

internal enum class Placement(
  val key: String,
) {
  ShelfButton("shelf_button"),

  ShelfFlyer("shelf_flyer"),

  CopyReady("copy_ready"),

  // The top of the store's own screen. Reserved: no screen reads it.
  StoreTop("store_top"),
  ;

  companion object {
    fun of(key: String): Placement? = entries.firstOrNull { it.key == key }
  }
}

/**
 * Only the foot style is built.
 */
internal enum class ShelfButtonStyle(
  val key: String,
) {
  Foot("foot"),
  ;

  companion object {
    fun of(key: String): ShelfButtonStyle? = entries.firstOrNull { it.key == key }
  }
}

internal fun StoreDisplay.enabled(placement: Placement): Boolean = placements[placement.key]?.enabled ?: true

/**
 * Falls back to the foot style when the document names none this release knows.
 */
internal val StoreDisplay.shelfButtonStyle: ShelfButtonStyle
  get() = placements[Placement.ShelfButton.key]?.style?.let(ShelfButtonStyle::of) ?: ShelfButtonStyle.Foot

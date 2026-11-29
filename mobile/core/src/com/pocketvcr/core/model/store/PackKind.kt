package com.pocketvcr.core.model.store

/**
 * Lists the kinds in the order the store lists them.
 */
internal enum class PackKind {
  Decks,
  Formats,
  Sleeves,
  Sounds,
  ;

  /**
   * Writes the kind as a promo's target, a usage count and a bundle's product id do.
   */
  val key: String get() = name.lowercase()
}

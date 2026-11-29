package com.pocketvcr.core.model.config

/**
 * Is checked on the device as well, since the standing changes while a document is kept.
 */
internal enum class Audience(
  val key: String,
) {
  Anyone("anyone"),
  Guest("guest"),
  Member("member"),
  ;

  companion object {
    /**
     * Gives null for an audience this release cannot name, which drops the promo: aimed at someone unknown, it
     * must not widen to everyone.
     */
    fun of(key: String): Audience? = entries.firstOrNull { it.key == key }
  }
}

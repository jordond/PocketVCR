package com.pocketvcr.core.model.config

/**
 * Uses the app's own words, so a tag is translated and in voice.
 */
internal enum class PromoTag(
  val key: String,
) {
  New("new"),
  Pick("pick"),
  Back("back"),
  None("none"),
  ;

  companion object {
    /**
     * Reads a tag this release does not know as no tag.
     */
    fun of(key: String): PromoTag = entries.firstOrNull { it.key == key } ?: None
  }
}

package com.pocketvcr.core.platform.app

import kotlin.jvm.JvmInline

/**
 * Holds a URI. The system opens it in whatever app handles it (browser, store, mail).
 */
@JvmInline
internal value class ExternalLink(
  val uri: String,
)

internal sealed interface AppListing {
  /**
   * [web] is the same page in a browser, for a device without the store app.
   */
  data class Listed(
    val app: ExternalLink,
    val web: ExternalLink,
  ) : AppListing

  /**
   * The store has no page for the app yet.
   */
  data object Pending : AppListing
}

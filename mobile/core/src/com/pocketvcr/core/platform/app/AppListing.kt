package com.pocketvcr.core.platform.app

import kotlin.jvm.JvmInline

/**
 * The system opens it in whichever app handles it: a web page, a store listing or an email.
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

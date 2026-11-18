package com.pocketvcr.core.platform.app

import kotlin.jvm.JvmInline

/** A URI the system opens in whichever app handles it: a web page, a store listing or an email. */
@JvmInline
value class Link(
  val uri: String,
)

/** The app's page in the store it ships through. */
sealed interface StoreListing {
  /** [app] opens the store app; [web] is the same page in a browser, for a device without one. */
  data class Listed(
    val app: Link,
    val web: Link,
  ) : StoreListing

  /** The app ships through a store that has no page for it yet, so there is nothing to open. */
  data object Pending : StoreListing
}

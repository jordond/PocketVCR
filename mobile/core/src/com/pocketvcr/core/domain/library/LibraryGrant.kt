package com.pocketvcr.core.domain.library

/** How much of the device's videos the user lets the app see. Cheap, so it is read again whenever a screen comes back. */
fun interface LibraryGrant {
  fun access(): LibraryAccess
}

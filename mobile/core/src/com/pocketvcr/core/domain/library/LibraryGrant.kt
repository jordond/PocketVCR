package com.pocketvcr.core.domain.library

import com.pocketvcr.core.model.library.LibraryAccess

/**
 * Cheap, so it is read again whenever a screen comes back.
 */
internal fun interface LibraryGrant {
  fun access(): LibraryAccess
}
